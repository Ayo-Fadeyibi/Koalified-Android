package com.koalified;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.koalified.Models.CalendarEvent;
import com.koalified.Parsing.IcsEventParser;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {

    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    @Test
    public void parserReadsCalendarEventsAndEscapesText() throws Exception {
        String calendar = "BEGIN:VCALENDAR\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:test-1\r\n"
                + "DTSTART;TZID=Australia/Brisbane:20260302T130000\r\n"
                + "DTEND;TZID=Australia/Brisbane:20260302T140000\r\n"
                + "SUMMARY:Functional and Logic Programming\\, APP01\r\n"
                + "LOCATION:09-216 - St Lucia\r\n"
                + "DESCRIPTION:COMP3400\\nStaff: Test\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";

        List<CalendarEvent> events = IcsEventParser.parse(
                new ByteArrayInputStream(calendar.getBytes(StandardCharsets.UTF_8))
        );

        assertEquals(1, events.size());
        CalendarEvent event = events.get(0);
        assertEquals("test-1", event.uid);
        assertEquals("Functional and Logic Programming, APP01", event.summary);
        assertEquals("Australia/Brisbane", event.timeZoneId);
        assertEquals("COMP3400\nStaff: Test", event.description);
        assertTrue(event.startMillis > 0);
        assertTrue(event.endMillis > event.startMillis);
    }
}