package app.regor.backend;

public enum FollowStatus {
    PENDING("pending"),
    ACCEPTED("accepted"),
    REJECTED("rejected");

    private final String value;

    FollowStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
