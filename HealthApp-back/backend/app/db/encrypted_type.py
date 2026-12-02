"""Колонка Text, значения которой шифруются при записи и расшифровываются при чтении."""

from sqlalchemy import Text
from sqlalchemy.types import TypeDecorator

from app.core.crypto import decrypt_value, encrypt_value


class EncryptedText(TypeDecorator):
    impl = Text
    cache_ok = True

    def process_bind_param(self, value, dialect):
        return None if value is None else encrypt_value(value)

    def process_result_value(self, value, dialect):
        return None if value is None else decrypt_value(value)
