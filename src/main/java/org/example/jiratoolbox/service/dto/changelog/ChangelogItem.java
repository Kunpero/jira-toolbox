package org.example.jiratoolbox.service.dto.changelog;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing a single field change in a changelog entry
 */
public class ChangelogItem {
    
    @JsonProperty("field")
    private String field;
    
    @JsonProperty("fieldtype")
    private String fieldtype;
    
    @JsonProperty("fieldId")
    private String fieldId;
    
    @JsonProperty("from")
    private String from;
    
    @JsonProperty("fromString")
    private String fromString;
    
    @JsonProperty("to")
    private String to;
    
    @JsonProperty("toString")
    private String toString;
    
    // Default constructor
    public ChangelogItem() {}
    
    // Constructor with required fields
    public ChangelogItem(String field, String fieldtype) {
        this.field = field;
        this.fieldtype = fieldtype;
    }
    
    // Getters and Setters
    public String getField() {
        return field;
    }
    
    public void setField(String field) {
        this.field = field;
    }
    
    public String getFieldtype() {
        return fieldtype;
    }
    
    public void setFieldtype(String fieldtype) {
        this.fieldtype = fieldtype;
    }
    
    public String getFieldId() {
        return fieldId;
    }
    
    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }
    
    public String getFrom() {
        return from;
    }
    
    public void setFrom(String from) {
        this.from = from;
    }
    
    public String getFromString() {
        return fromString;
    }
    
    public void setFromString(String fromString) {
        this.fromString = fromString;
    }
    
    public String getTo() {
        return to;
    }
    
    public void setTo(String to) {
        this.to = to;
    }
    
    public String getToString() {
        return toString;
    }
    
    public void setToString(String toString) {
        this.toString = toString;
    }
    
    @Override
    public String toString() {
        return "ChangelogItem{" +
                "field='" + field + '\'' +
                ", fieldtype='" + fieldtype + '\'' +
                ", fieldId='" + fieldId + '\'' +
                ", from='" + from + '\'' +
                ", fromString='" + fromString + '\'' +
                ", to='" + to + '\'' +
                ", toString='" + toString + '\'' +
                '}';
    }
}
