package app.regor.desktop;

enum SwipeDecision {
    NONE, LIKE, IGNORE;
    static SwipeDecision from(double distance) {
        if (distance >= 95) return LIKE;
        if (distance <= -95) return IGNORE;
        return NONE;
    }
}
