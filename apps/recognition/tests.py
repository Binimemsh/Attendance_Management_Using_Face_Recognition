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
