import django.db.models.deletion
from django.db import migrations, models


class Migration(migrations.Migration):

    dependencies = [
        ('attendance', '0003_attendancesession_recognition_status'),
        ('recognition', '0004_faceenrollment_embedding_dimensions_and_more'),
    ]

    operations = [
        migrations.AddField(
            model_name='recognitionjob',
            name='session',
            field=models.ForeignKey(blank=True, null=True, on_delete=django.db.models.deletion.CASCADE, related_name='recognition_jobs', to='attendance.attendancesession'),
        ),
        migrations.AddField(
            model_name='recognitionjob',
            name='provider',
            field=models.CharField(default='mock', max_length=50),
        ),
        migrations.AddField(
            model_name='recognitionjob',
            name='provider_job_id',
            field=models.CharField(blank=True, max_length=100),
        ),
        migrations.AddField(
            model_name='recognitionjob',
            name='response_payload',
            field=models.JSONField(blank=True, default=dict),
        ),
        migrations.AddField(
            model_name='recognitionjob',
            name='error_message',
            field=models.TextField(blank=True),
        ),
        migrations.AddField(
            model_name='recognitionjob',
            name='updated_at',
            field=models.DateTimeField(auto_now=True),
        ),
    ]
