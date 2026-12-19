import django.db.models.deletion
from django.db import migrations, models


class Migration(migrations.Migration):

    dependencies = [
        ('accounts', '0006_user_password_changed_at'),
        ('academics', '0004_academiccalendarevent'),
    ]

    operations = [
        migrations.AddField(
            model_name='assignment',
            name='lecturer',
            field=models.ForeignKey(blank=True, null=True, on_delete=django.db.models.deletion.SET_NULL, related_name='created_assignments', to='accounts.lecturerprofile'),
        ),
    ]
