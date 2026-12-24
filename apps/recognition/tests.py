import os

import numpy as np
import pytest
from PIL import Image

from apps.recognition.facenet import FaceEmbeddingInference


MODEL_DIRECTORY = r"C:\Users\Biniam\AndroidStudioProjects\model"


@pytest.mark.parametrize("checkpoint_name", ["best.pt", "last.pt", "face_model.pt"])
def test_exact_facenet_strict_checkpoint_loading(checkpoint_name):
    checkpoint_path = os.path.join(MODEL_DIRECTORY, checkpoint_name)
    inference = FaceEmbeddingInference(checkpoint_path)
    assert inference.strict_loading_result is not None
    assert str(inference.strict_loading_result) == "<All keys matched successfully>"


def test_exact_facenet_output_and_normalization():
    inference = FaceEmbeddingInference(
        os.path.join(MODEL_DIRECTORY, "face_model.pt")
    )
    embeddings = inference.embed_batch([
        Image.new("RGB", (112, 112), (128, 128, 128)),
        Image.new("RGB", (112, 112), (128, 128, 128)),
    ])
    assert embeddings.shape == (2, 512)
    assert embeddings.dtype == np.float32
    assert np.allclose(np.linalg.norm(embeddings, axis=1), 1.0, atol=1e-6)
    assert inference.threshold == 0.37


def test_large_embedding_batches_are_chunked_without_dropping_faces():
    import torch

    class BatchRecordingModel(torch.nn.Module):
        def __init__(self):
            super().__init__()
            self.batch_sizes = []

        def forward(self, batch):
            self.batch_sizes.append(batch.shape[0])
            means = batch.mean(dim=(2, 3))
            return torch.nn.functional.pad(means, (0, 509))

    inference = FaceEmbeddingInference.__new__(FaceEmbeddingInference)
    inference.device = torch.device("cpu")
    inference.use_flip_aug = False
    inference.model = BatchRecordingModel().eval()

    embeddings = inference.embed_batch([
        Image.new("RGB", (112, 112), (120, 130, 140))
        for _ in range(33)
    ])

    assert embeddings.shape == (33, 512)
    assert inference.model.batch_sizes == [32, 1]


def test_default_model_path_resolves_repository_checkpoint(monkeypatch):
    monkeypatch.delenv("FACE_RECOGNITION_MODEL_PATH", raising=False)
    inference = FaceEmbeddingInference()
    expected_path = os.path.abspath(
        os.path.join(os.path.dirname(__file__), "..", "..", "..", "model", "face_model.pt")
    )
    assert str(inference.model_path) == expected_path


def test_enrollment_template_mean_is_unit_normalized(monkeypatch):
    from apps.recognition.views import RecognitionProvider

    vectors = np.zeros((3, 512), dtype=np.float32)
    vectors[:, 0] = 0.6
    vectors[:, 1] = 0.8

    class FixedInference:
        threshold = 0.37

        @staticmethod
        def embed_batch(_images):
            return vectors

    monkeypatch.setattr(
        "apps.recognition.facenet.FaceEmbeddingInference",
        lambda: FixedInference(),
    )

    stored, per_image, inference = RecognitionProvider().generate_embedding(["a", "b", "c"])
    template = np.frombuffer(stored, dtype=np.float32)
    assert per_image.shape == (3, 512)
    assert np.isclose(np.linalg.norm(template), 1.0, atol=1e-6)
    assert inference.threshold == 0.37
