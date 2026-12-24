from django.contrib import admin
from django.utils import timezone
from .models import RecognitionJob, FaceEnrollment, FaceEnrollmentImage

admin.site.register(RecognitionJob)


class FaceEnrollmentImageInline(admin.TabularInline):
    model = FaceEnrollmentImage
    extra = 0
    readonly_fields = ['sequence', 'angle', 'uploaded_at', 'is_temporary']


@admin.register(FaceEnrollment)
class FaceEnrollmentAdmin(admin.ModelAdmin):
    list_display = [
        'student', 'status', 'consent_given', 'submitted_at',
        'reviewed_by', 'reviewed_at'
    ]
    list_filter = ['status', 'consent_given', 'submitted_at']
    search_fields = [
        'student__student_id',
        'student__user__university_id',
        'student__user__first_name',
        'student__user__last_name',
    ]
    readonly_fields = [
        'student', 'consented_at', 'submitted_at', 'reviewed_by',
        'reviewed_at', 'embedding_dimensions', 'model_name',
        'model_threshold', 'created_at', 'updated_at'
    ]
    inlines = [FaceEnrollmentImageInline]
    actions = ['approve_selected', 'reject_selected']

    @admin.action(description='Approve selected face enrollments')
    def approve_selected(self, request, queryset):
        updated = queryset.filter(status='PENDING_VERIFICATION').update(
            status='VERIFIED',
            rejection_reason='',
            reviewed_by=request.user,
            reviewed_at=timezone.now(),
        )
        self.message_user(request, f'{updated} face enrollment(s) approved.')

    @admin.action(description='Reject selected face enrollments')
    def reject_selected(self, request, queryset):
        updated = queryset.filter(status='PENDING_VERIFICATION').update(
            status='REJECTED',
            rejection_reason='Rejected from the Django administration review.',
            reviewed_by=request.user,
            reviewed_at=timezone.now(),
        )
        self.message_user(request, f'{updated} face enrollment(s) rejected.')