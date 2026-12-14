from django.contrib import admin
from django.urls import path, include
from django.conf import settings
from django.conf.urls.static import static

urlpatterns = [
    path('admin/', admin.site.urls),
    path('api/v1/', include('apps.accounts.urls')),
    path('api/v1/', include('apps.academics.urls')),
    path('api/v1/', include('apps.attendance.urls')),
    path('api/v1/academics/', include('apps.academics.urls')),
    path('api/v1/audit/', include('apps.audit.urls')),
    path('api/v1/attendance/', include('apps.attendance.urls')),
    path('api/v1/recognition/', include('apps.recognition.urls')),
] + static(settings.MEDIA_URL, document_root=settings.MEDIA_ROOT)
