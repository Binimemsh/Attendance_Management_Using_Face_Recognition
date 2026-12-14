import pytest
from django.core.exceptions import ValidationError
from django.db import IntegrityError
from apps.accounts.models import User
from apps.accounts.validators import validate_university_id


@pytest.mark.django_db
class TestUniversityIdValidation:

    @pytest.mark.parametrize("valid_id", [
        "DBU20260001",
        "DBU2026TECH1",
        "DBU-CS-2026",
        "DBU_STAFF_99",
        "DBU1234",
    ])
    def test_valid_university_ids(self, valid_id):
        # Should not raise ValidationError
        validate_university_id(valid_id)
        user = User.objects.create(
            university_id=valid_id,
            username=valid_id,
            email=f"{valid_id.lower()}@dbu.edu.et",
            role='STUDENT',
        )
        assert user.university_id == valid_id

    @pytest.mark.parametrize("invalid_id", [
        "AAU20260001",    # Wrong prefix (not DBU)
        "DBU",            # Too short (< 7 chars)
        "DBU12",          # Too short (< 7 chars)
        "dbu20260001",    # Lowercase prefix
        "DBU@2026!#",     # Disallowed characters
        "",               # Empty
        None,             # None
    ])
    def test_invalid_university_ids(self, invalid_id):
        with pytest.raises(ValidationError):
            validate_university_id(invalid_id)

    def test_duplicate_university_id_rejected(self):
        User.objects.create(
            university_id="DBU2026DUP1",
            username="DBU2026DUP1",
            email="dup1@dbu.edu.et",
            role='STUDENT',
        )
        with pytest.raises(IntegrityError):
            User.objects.create(
                university_id="DBU2026DUP1",
                username="different_username",
                email="dup2@dbu.edu.et",
                role='STUDENT',
            )
