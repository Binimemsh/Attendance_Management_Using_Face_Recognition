from django.db import models

class RecognitionJob(models.Model):
    status = models.CharField(max_length=20, default='QUEUED')
    created_at = models.DateTimeField(auto_now_add=True)