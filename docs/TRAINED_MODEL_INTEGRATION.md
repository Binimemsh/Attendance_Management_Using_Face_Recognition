# Trained Model Integration

The original notebook recovered from the user's Downloads is reproduced exactly
in `apps/recognition/facenet.py`.

## Architecture
- PyTorch custom `Block` residual CNN
- `FaceNet` with 64, 128, 256 and 512 residual stages
- Two residual blocks per stage
- 512-D embedding head
- `ArcFace` kept as training metadata and not loaded as identity templates

## Preprocessing
- RGB
- 112 x 112
- Float32
- CHW
- `(pixel - 127.5) / 128.0`

## Embedding extraction
Inference uses the notebook's horizontal-flip augmentation:

`e = model(x) + model(x.flip(3)); F.normalize(e.float())`

## Checkpoints
Strict loading against the exact `FaceNet` architecture succeeded for:
- `best.pt`
- `last.pt`
- `face_model.pt`

All three reported `<All keys matched successfully>`. `face_model.pt` is the
default inference checkpoint because it contains the selected threshold.

## Verification
- Batch CPU inference produced `(batch, 512)` float32 normalized embeddings.
- All loaded checkpoint state dictionaries matched exactly.
- The threshold in `face_model.pt` equals `results.json`: `0.41484665870666504`.
- Test accuracy: `91.3777768611908%`
- Unseen rank-1: `86.2666666507721%`
- Unseen genuine acceptance: `42.126315789473684%`
- Unseen false acceptance: `0.15142857142857143%`

The threshold is a validation threshold, not a calibrated production DBU policy.

## Enrollment storage
The system stores one combined normalized embedding for the approved FRONT,
LEFT and RIGHT enrollment set plus a separate normalized 512-D embedding per
image. The ArcFace weights are not used as student identity templates.
