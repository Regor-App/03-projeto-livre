package app.regor.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Personal, in-memory workspace. Never publishes or transfers content. */
final class StudyWorkspace {
    static final int MAX_DRAFTS = 30;
    static final int MAX_LENGTH = 1000;

    enum Topic {
        PROGRAMMING("Programação"), SCIENCE("Ciências"), DESIGN("Design"),
        STUDY("Estudos e projetos");
        private final String label;
        Topic(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    record Draft(UUID id, Topic topic, String body) {}
    private final List<Draft> drafts = new ArrayList<>();

    List<Draft> drafts() { return List.copyOf(drafts); }

    Draft save(UUID id, Topic topic, String text) {
        if (topic == null || text == null) throw new IllegalArgumentException("Selecione um tema e escreva um texto.");
        String body = text.strip();
        if (body.isEmpty() || body.codePointCount(0, body.length()) > MAX_LENGTH)
            throw new IllegalArgumentException("Use de 1 a 1.000 caracteres.");
        if (id != null) {
            for (int i = 0; i < drafts.size(); i++) {
                if (drafts.get(i).id().equals(id)) {
                    var updated = new Draft(id, topic, body);
                    drafts.set(i, updated);
                    return updated;
                }
            }
            throw new IllegalArgumentException("Rascunho não encontrado.");
        }
        if (drafts.size() >= MAX_DRAFTS) throw new IllegalArgumentException("Limite de 30 rascunhos nesta sessão.");
        var created = new Draft(UUID.randomUUID(), topic, body);
        drafts.addFirst(created);
        return created;
    }

    void remove(UUID id) { drafts.removeIf(draft -> draft.id().equals(id)); }
}
