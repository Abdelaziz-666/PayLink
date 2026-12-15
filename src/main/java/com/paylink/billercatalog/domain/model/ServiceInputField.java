package com.paylink.billercatalog.domain.model;

import com.paylink.billercatalog.domain.enums.CatalogEnums.FieldDataType;
import com.paylink.billercatalog.domain.exception.BillerCatalogException;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record ServiceInputField(
        UUID fieldId,
        UUID serviceId,
        String fieldKey,
        String label,
        FieldDataType dataType,
        String validationRegex,
        boolean required
) {
    public ServiceInputField {
        if (fieldKey == null || fieldKey.isBlank()) {
            throw BillerCatalogException.invalidInput("Field key cannot be blank");
        }
        if (label == null || label.isBlank()) {
            throw BillerCatalogException.invalidInput("Field label cannot be blank");
        }
        Objects.requireNonNull(dataType, "Field data type is required");
        fieldId = fieldId != null ? fieldId : UUID.randomUUID();
        fieldKey = fieldKey.trim();
        label = label.trim();
    }

    public void validateValue(String value) {
        boolean isEmpty = (value == null || value.isBlank());
        if (required && isEmpty) {
            throw BillerCatalogException.invalidInput("Missing required field: " + fieldKey);
        }
        if (!isEmpty && validationRegex != null && !validationRegex.isBlank()) {
            if (!Pattern.matches(validationRegex, value.trim())) {
                throw BillerCatalogException.invalidInput(
                        "Invalid format for field '" + fieldKey + "' (" + label + ")"
                );
            }
        }
    }
}