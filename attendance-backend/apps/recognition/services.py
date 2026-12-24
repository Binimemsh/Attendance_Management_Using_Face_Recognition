from abc import ABC, abstractmethod


class RecognitionProvider(ABC):
    @abstractmethod
    def recognize(self, session, image_paths):
        raise NotImplementedError


class MockRecognitionProvider(RecognitionProvider):
    """Deterministic test provider with the provider-independent response contract."""

    def recognize(self, session, image_paths):
        return {
            'job_id': f'REC-{session.id}',
            'status': 'COMPLETED',
            'results': [],
            'unrecognized_faces': [],
            'processing_summary': {
                'identified': 0,
                'unidentified': 0,
                'duplicates': 0,
                'image_count': len(image_paths),
            },
        }


class PrivateApiRecognitionProvider(RecognitionProvider):
    def recognize(self, session, image_paths):
        raise NotImplementedError('Configure PRIVATE_RECOGNITION_API_URL and provider credentials.')


class LocalPythonRecognitionProvider(RecognitionProvider):
    def recognize(self, session, image_paths):
        raise NotImplementedError('Configure the local Python recognition inference provider.')
