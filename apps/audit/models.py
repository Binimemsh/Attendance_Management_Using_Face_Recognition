from django.db import models
from django.conf import settings


class AuditLog(models.Model):
    """
    Immutable record of significant administrative operations.
    Never stores passwords, tokens, or other authentication secrets.
    """
    actor = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.SET_NULL,
        null=True,
        related_name='audit_actions',
        help_text="User who performed the action."
    )
    action = models.CharField(max_length=100, db_index=True)
    target_model = models.CharField(max_length=100, blank=True)
    target_id = models.CharField(max_length=64, blank=True)
    target_repr = models.CharField(max_length=255, blank=True)
    metadata = models.JSONField(default=dict, blank=True,
                                help_text="Safe contextual metadata. No secrets.")
    ip_address = models.GenericIPAddressField(null=True, blank=True)
    timestamp = models.DateTimeField(auto_now_add=True, db_index=True)

    class Meta:
        ordering = ['-timestamp']
        verbose_name = 'Audit Log'
        verbose_name_plural = 'Audit Logs'

    def __str__(self):
        actor = self.actor.university_id if self.actor else 'System'
        return f"[{self.timestamp:%Y-%m-%d %H:%M}] {actor} → {self.action}"


def audit_log(actor, action, target=None, metadata=None, request=None):
    """
    Helper to create an AuditLog record from anywhere in the codebase.

    Usage:
        audit_log(request.user, 'ACCOUNT_CREATED', target=new_user,
                  metadata={'role': 'STUDENT'}, request=request)
    """
    target_model = ''
    target_id = ''
    target_repr = ''

    if target is not None:
        target_model = type(target).__name__
        target_id = str(getattr(target, 'pk', '') or '')
        target_repr = str(target)[:255]

    ip = None
    if request:
        ip = request.META.get('REMOTE_ADDR')

    # Ensure no sensitive keys are present
    safe_meta = {}
    if metadata:
        FORBIDDEN = {'password', 'token', 'secret', 'key', 'hash'}
        for k, v in metadata.items():
            if not any(f in k.lower() for f in FORBIDDEN):
                safe_meta[k] = v

    AuditLog.objects.create(
        actor=actor,
        action=action,
        target_model=target_model,
        target_id=target_id,
        target_repr=target_repr,
        metadata=safe_meta,
        ip_address=ip,
    )
