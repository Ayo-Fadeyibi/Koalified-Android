package com.koalified.Models;

import java.util.Date;

public class CalendarEvent {
    public final String uid;
    public final String summary;
    public final String location;
    public final String description;
    public final Date start;
    public final Date end;
    public final String timeZoneId;

    public CalendarEvent(
            String uid,
            String summary,
            String location,
            String description,
            Date start,
            Date end,
            String timeZoneId) {
        this.uid = uid;
        this.summary = summary;
        this.location = location;
        this.description = description;
        this.start = start;
        this.end = end;
        this.timeZoneId = timeZoneId;
    }
}