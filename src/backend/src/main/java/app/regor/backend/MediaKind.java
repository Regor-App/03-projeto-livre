package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;



public enum MediaKind {
    IMAGE("image"),
    VIDEO("video");

    private final String value;

    MediaKind(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static MediaKind fromValue(String value) {
        for (MediaKind kind : values()) {
            if (kind.value.equalsIgnoreCase(value)) {
                return kind;
            }
        }
        throw new BadRequestException("Unknown media type");
    }
}
