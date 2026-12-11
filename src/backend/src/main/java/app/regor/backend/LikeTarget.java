package app.regor.backend;

import app.regor.backend.ApiExceptions.BadRequestException;



public enum LikeTarget {
    POST("post"),
    COMMENT("comment"),
    STORY("story");

    private final String value;

    LikeTarget(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static LikeTarget fromValue(String value) {
        for (LikeTarget target : values()) {
            if (target.value.equalsIgnoreCase(value)) {
                return target;
            }
        }
        throw new BadRequestException("Unknown like target");
    }
}
