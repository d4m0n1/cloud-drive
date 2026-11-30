package com.d4m0n1.clouddrive.auth.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class UserLocaleConverter implements AttributeConverter<UserLocale, String> {

    @Override
    public String convertToDatabaseColumn(UserLocale locale) {
        return locale == null ? null : locale.code();
    }

    @Override
    public UserLocale convertToEntityAttribute(String code) {
        return code == null ? null : UserLocale.fromCode(code);
    }
}
