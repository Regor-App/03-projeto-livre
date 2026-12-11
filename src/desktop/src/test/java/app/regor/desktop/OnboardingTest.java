package app.regor.desktop;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OnboardingTest {
    @Test void dateAcceptsDigitsAndPastedFormattedDates() {
        var raw = BirthDateInput.edit("", 0, 0, "25062008", 0);
        assertEquals("25/06/2008", raw.text());
        assertEquals(10, raw.caret());
        assertEquals(raw, BirthDateInput.edit("", 0, 0, "25/06/2008", 0));
        assertEquals(LocalDate.of(2008,6,25), BirthDateInput.parse(raw.text()));
        assertNull(BirthDateInput.edit("",0,0,"abc",0));
        assertNull(BirthDateInput.edit("",0,0,"123456789",0));
    }

    @Test void dateSupportsTypingAndEditing() {
        var current = new BirthDateInput.Edit("",0);
        for(char digit : "25062008".toCharArray())
            current = BirthDateInput.edit(current.text(),current.caret(),current.caret(),String.valueOf(digit),current.caret());
        assertEquals("25/06/2008",current.text());
        assertEquals("20/62/008",BirthDateInput.edit(current.text(),2,3,"",3).text());
        assertEquals("25/62/008",BirthDateInput.edit(current.text(),2,3,"",2).text());
        assertEquals("01/06/2008",BirthDateInput.edit(current.text(),0,2,"01",2).text());
        assertEquals("",BirthDateInput.edit(current.text(),0,10,"",10).text());
    }

    @Test void strictDateRejectsImpossibleOrIncompleteDates() {
        assertThrows(java.time.DateTimeException.class, () -> BirthDateInput.parse("31/02/2008"));
        assertThrows(java.time.DateTimeException.class, () -> BirthDateInput.parse("29/02/2007"));
        assertThrows(java.time.DateTimeException.class, () -> BirthDateInput.parse("25/06/20"));
        assertEquals(LocalDate.of(2008,2,29),BirthDateInput.parse("29/02/2008"));
    }

    @Test void ageRespectsBirthdayAndRejectsInvalidDates() {
        var today=LocalDate.of(2026,12,11);
        assertEquals(18,SupabaseOnboarding.age(LocalDate.of(2008,12,11),today));
        assertEquals(17,SupabaseOnboarding.age(LocalDate.of(2008,12,12),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(LocalDate.of(2014,12,11),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(today.plusDays(1),today));
        assertThrows(IllegalArgumentException.class,()->SupabaseOnboarding.age(null,today));
    }
}
