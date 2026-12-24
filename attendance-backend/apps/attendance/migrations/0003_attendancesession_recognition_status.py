import django.db.models.deletion
from django.db import migrations, models


class Migration(migrations.Migration):

    dependencies = [
        ('attendance', '0002_attendancesession_academic_year_and_more'),
    ]

    operations = [
        migrations.AddField(
            model_name='attendancesession',
            name='schedule',
            field=models.ForeignKey(blank=True, null=True, on_delete=django.db.models.deletion.SET_NULL, related_name='attendance_sessions', to='academics.classschedule'),
        ),
        migrations.AddField(
            model_name='attendancesession',
            name='recognition_status',
            field=models.CharField(
                choices=[('NOT_STARTED', 'Not started'), ('QUEUED', 'Queued'), ('PROCESSING', 'Processing'), ('COMPLETED', 'Completed'), ('FAILED', 'Failed')],
                default='NOT_STARTED',
                max_length=20,
            ),
        ),
    ]
