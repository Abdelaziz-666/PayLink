package com.paylink.billercatalog.infrastructure.persistence.entity;

import com.paylink.billercatalog.domain.enums.CatalogEnums.FieldDataType;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "service_input_fields")
public class ServiceInputFieldEntity {

    @Id
    @Column(name = "field_id", nullable = false)
    private UUID fieldId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private ServiceEntity service;

    @Column(name = "field_key", nullable = false, length = 60)
    private String fieldKey;

    @Column(name = "label", nullable = false, length = 120)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 20)
    private FieldDataType dataType;

    @Column(name = "validation_regex", length = 255)
    private String validationRegex;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    protected ServiceInputFieldEntity() {}

    public ServiceInputFieldEntity(UUID fieldId, ServiceEntity service, String fieldKey,
                                   String label, FieldDataType dataType,
                                   String validationRegex, boolean required) {
        this.fieldId = fieldId;
        this.service = service;
        this.fieldKey = fieldKey;
        this.label = label;
        this.dataType = dataType;
        this.validationRegex = validationRegex;
        this.required = required;
    }

    public UUID getFieldId() { return fieldId; }
    public ServiceEntity getService() { return service; }
    public String getFieldKey() { return fieldKey; }
    public String getLabel() { return label; }
    public FieldDataType getDataType() { return dataType; }
    public String getValidationRegex() { return validationRegex; }
    public boolean isRequired() { return required; }
}