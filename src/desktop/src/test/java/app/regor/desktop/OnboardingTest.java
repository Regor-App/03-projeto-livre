package app.regor.desktop;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OnboardingTest {
    @Test void ageRespectsBirthdayAndRejectsInvalidDates() {
        var today=LocalDate.of(2026,12,11);
        assertEquals(18,SupabaseOnboarding.age(LocalDate.of(2008,12,11),today));
        assertEquals(17,SupabaseOnboarding.age(LocalDate.of(2008,12,12),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(LocalDate.of(2014,12,11),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(today.plusDays(1),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(null,today));
    }
}
