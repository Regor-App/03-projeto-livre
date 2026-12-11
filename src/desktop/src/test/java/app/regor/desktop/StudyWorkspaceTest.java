package app.regor.desktop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StudyWorkspaceTest {
    @Test void savesEditsAndRemovesWithinSession() {
        var model = new StudyWorkspace();
        var draft = model.save(null, StudyWorkspace.Topic.STUDY, "  Projeto  ");
        assertEquals("Projeto", draft.body());
        var updated = model.save(draft.id(), StudyWorkspace.Topic.DESIGN, "Nova ideia");
        assertEquals(draft.id(), updated.id());
        assertEquals(1, model.drafts().size());
        assertEquals("Nova ideia", model.drafts().getFirst().body());
        assertTrue(new StudyWorkspace().drafts().isEmpty());
        model.remove(draft.id());
        assertTrue(model.drafts().isEmpty());
    }

    @Test void rejectsInvalidOrExcessiveDrafts() {
        var model = new StudyWorkspace();
        assertThrows(IllegalArgumentException.class, () -> model.save(null, StudyWorkspace.Topic.STUDY, " "));
        assertThrows(IllegalArgumentException.class, () -> model.save(null, StudyWorkspace.Topic.STUDY, "a".repeat(1001)));
        assertThrows(IllegalArgumentException.class, () -> model.save(null, null, "texto"));
        for (int i = 0; i < StudyWorkspace.MAX_DRAFTS; i++)
            model.save(null, StudyWorkspace.Topic.STUDY, "Ideia " + i);
        assertThrows(IllegalArgumentException.class, () -> model.save(null, StudyWorkspace.Topic.STUDY, "Extra"));
    }
}
