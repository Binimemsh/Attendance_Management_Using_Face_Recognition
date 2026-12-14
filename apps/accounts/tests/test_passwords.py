import pytest
from django.core.exceptions import ValidationError
from django.contrib.auth.password_validation import validate_password
from apps.accounts.models import User
from apps.accounts.validators import ComplexPasswordValidator


@pytest.mark.django_db
class TestPasswordSecurityPolicy:

    def setup_method(self):
        self.validator = ComplexPasswordValidator(min_length=12)

    def test_strong_password_passes(self):
        # Meets: length >= 12, uppercase, lowercase, digit, special character
        strong_pass = "StrongPassword2026!"
        self.validator.validate(strong_pass)
        # Also passes through Django's configured auth password validators
        validate_password(strong_pass)

    def test_password_too_short_rejected(self):
        short_pass = "Abc1!def2"  # 9 chars < 12
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(short_pass)
        assert "at least 12 characters" in str(exc.value)

    def test_password_missing_uppercase_rejected(self):
        no_upper = "lowercaseonly123!"
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(no_upper)
        assert "uppercase" in str(exc.value)

    def test_password_missing_lowercase_rejected(self):
        no_lower = "UPPERCASEONLY123!"
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(no_lower)
        assert "lowercase" in str(exc.value)

    def test_password_missing_digit_rejected(self):
        no_digit = "NoNumbersHereAtAll!"
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(no_digit)
        assert "number" in str(exc.value)

    def test_password_missing_special_char_rejected(self):
        no_special = "NoSpecialChars2026"
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(no_special)
        assert "special character" in str(exc.value)

    def test_password_containing_university_id_rejected(self):
        user = User(university_id="DBU2026STUD9", username="DBU2026STUD9")
        pass_with_id = "DBU2026STUD9_Secret1!"
        with pytest.raises(ValidationError) as exc:
            self.validator.validate(pass_with_id, user=user)
        assert "University ID" in str(exc.value)

    def test_password_hashing_security(self):
        user = User.objects.create(
            university_id="DBU2026HASH1",
            username="DBU2026HASH1",
            email="hash@dbu.edu.et",
        )
        plain_secret = "SecurePassword123!"
        user.set_password(plain_secret)
        user.save()

        # Password must NOT be stored in plaintext
        assert user.password != plain_secret
        assert user.password.startswith("pbkdf2_sha256$")
        # Check password verifies
        assert user.check_password(plain_secret) is True
        assert user.check_password("WrongPassword123!") is False
