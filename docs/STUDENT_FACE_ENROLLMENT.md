# Student Face Enrollment

Face enrollment is separate from Android device biometric unlock.

## States
- `NOT_REGISTERED`
- `PENDING_PROCESSING`
- `PENDING_VERIFICATION`
- `VERIFIED`
- `REJECTED`
- `SUSPENDED`

## Workflow
1. Student explicitly gives consent.
2. Student captures and uploads 3–5 JPEG or PNG images, at most 10 MB each.
3. The configured recognition provider boundary generates a protected embedding.
4. Enrollment enters `PENDING_VERIFICATION`.
5. An authorized Admin or Lecturer reviews and approves or rejects it.
6. Only `VERIFIED` status represents an approved classroom recognition enrollment.

Raw embeddings are not exposed by ordinary student APIs. Students cannot approve
their own enrollment or modify official attendance through this workflow.
