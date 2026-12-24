import math
import os
from pathlib import Path
from typing import Iterable, Sequence

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F
from PIL import Image

FACE_MODEL_VERSION = "face_model.pt:face-crop-v2"
FACE_MATCH_THRESHOLD = 0.37
_INFERENCE_BATCH_SIZE = 32


def conv3(in_channels: int, out_channels: int, stride: int = 1) -> nn.Conv2d:
    return nn.Conv2d(
        in_channels, out_channels, 3, stride, 1, bias=False
    )


class Block(nn.Module):
    def __init__(self, in_channels: int, out_channels: int, stride: int):
        super().__init__()
        self.body = nn.Sequential(
            nn.BatchNorm2d(in_channels),
            conv3(in_channels, out_channels),
            nn.BatchNorm2d(out_channels),
            nn.ReLU(inplace=True),
            conv3(out_channels, out_channels, stride),
            nn.BatchNorm2d(out_channels),
        )
        self.short = (
            nn.Identity()
            if in_channels == out_channels and stride == 1
            else nn.Sequential(
                nn.Conv2d(in_channels, out_channels, 1, stride, bias=False),
                nn.BatchNorm2d(out_channels),
            )
        )

    def forward(self, x):
        return self.body(x) + self.short(x)


class FaceNet(nn.Module):
    def __init__(self, dim: int = 512):
        super().__init__()
        layers = [
            conv3(3, 64),
            nn.BatchNorm2d(64),
            nn.ReLU(inplace=True),
        ]
        channels = 64
        for out_channels in (64, 128, 256, 512):
            layers += [
                Block(channels, out_channels, 2),
                Block(out_channels, out_channels, 1),
            ]
            channels = out_channels
        self.features = nn.Sequential(*layers)
        self.head = nn.Sequential(
            nn.BatchNorm2d(512),
            nn.Dropout(0.4),
            nn.Flatten(),
            nn.Linear(512 * 7 * 7, dim),
            nn.BatchNorm1d(dim),
        )

    def forward(self, x):
        return self.head(self.features(x))


class ArcFace(nn.Module):
    def __init__(self, dim: int, n_classes: int, s: float):
        super().__init__()
        self.s = s
        self.weight = nn.Parameter(torch.randn(n_classes, dim) * 0.01)

    def cosine(self, embedding):
        return F.linear(
            F.normalize(embedding.float()), F.normalize(self.weight)
        )

    def forward(self, embedding, labels, margin):
        cos = self.cosine(embedding).clamp(-1 + 1e-7, 1 - 1e-7)
        rows = torch.arange(len(labels), device=labels.device)
        theta = torch.acos(cos[rows, labels])
        logits = cos.clone()
        logits[rows, labels] = torch.cos(
            (theta + margin).clamp(max=math.pi)
        )
        return logits * self.s


class FaceEmbeddingInference:
    model_version = FACE_MODEL_VERSION

    def __init__(
        self,
        model_path: str | os.PathLike | None = None,
        use_flip_aug: bool = True,
        device: str | None = None,
    ):
        default_model_path = Path(__file__).resolve().parents[3] / "model" / "face_model.pt"
        self.model_path = Path(
            model_path
            or os.getenv(
                "FACE_RECOGNITION_MODEL_PATH",
                str(default_model_path),
            )
        )
        self.use_flip_aug = use_flip_aug
        self.device = torch.device(
            device or ("cuda" if torch.cuda.is_available() else "cpu")
        )
        self.model = FaceNet(dim=512)
        if not self.model_path.is_file():
            raise FileNotFoundError(
                f"Face recognition checkpoint not found: {self.model_path}"
            )

        checkpoint = torch.load(
            self.model_path, map_location=self.device, weights_only=False
        )
        state_dict = checkpoint.get("model", checkpoint)
        incompatible = self.model.load_state_dict(state_dict, strict=True)
        self.model.to(self.device)
        self.model.eval()
        self.strict_loading_result = incompatible
        self.threshold = FACE_MATCH_THRESHOLD

    @staticmethod
    def to_tensor(image: Image.Image) -> torch.Tensor:
        if image.mode != "RGB":
            image = image.convert("RGB")
        if image.size != (112, 112):
            image = image.resize((112, 112), Image.Resampling.BILINEAR)
        pixels = np.array(image, dtype=np.float32)
        tensor = torch.from_numpy(pixels).permute(2, 0, 1)
        return (tensor - 127.5) / 128.0

    def embed_image(self, image_or_path) -> np.ndarray:
        embeddings = self.embed_batch([image_or_path])
        return embeddings[0]

    def embed_batch(
        self, images: Sequence[Image.Image | str | os.PathLike]
    ) -> np.ndarray:
        if not images:
            raise ValueError("At least one image is required.")
        if len(images) > _INFERENCE_BATCH_SIZE:
            return np.concatenate(
                [
                    self.embed_batch(images[start:start + _INFERENCE_BATCH_SIZE])
                    for start in range(0, len(images), _INFERENCE_BATCH_SIZE)
                ],
                axis=0,
            )

        tensors = []
        for item in images:
            if isinstance(item, (str, os.PathLike)):
                try:
                    with Image.open(item) as image:
                        tensors.append(self.to_tensor(image))
                except Exception as exc:
                    raise ValueError(
                        f"Invalid or unreadable face image: {item}"
                    ) from exc
            elif isinstance(item, Image.Image):
                tensors.append(self.to_tensor(item))
            else:
                raise TypeError(
                    "Images must be PIL images or readable file paths."
                )

        batch = torch.stack(tensors).to(self.device)
        with torch.inference_mode():
            embedding = self.model(batch)
            if self.use_flip_aug:
                embedding = embedding + self.model(batch.flip(3))
            embedding = F.normalize(embedding.float(), dim=1)

        result = embedding.detach().cpu().numpy().astype(np.float32)
        if result.shape[1] != 512:
            raise RuntimeError(
                f"Expected 512-dimensional embeddings, got {result.shape[1]}."
            )
        norms = np.linalg.norm(result, axis=1)
        if not np.all(np.isfinite(result)) or np.any(norms <= 0):
            raise RuntimeError("Model produced invalid embeddings.")
        return result
