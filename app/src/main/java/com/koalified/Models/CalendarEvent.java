package com.koalified.Models;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "calendar_events")
public class CalendarEvent {
    @PrimaryKey
    @NonNull
    public String key;

    public String uid;
    public String summary;
    public String location;
    public String description;
    public long startMillis;
    public long endMillis;
    public String timeZoneId;
    public String sourceId;

    public CalendarEvent(
            String uid,
            String summary,
            String location,
            String description,
            long startMillis,
            long endMillis,
            String timeZoneId,
            String sourceId
    ) {
        this.key = sourceId + "|" + uid;
        this.uid = uid;
        this.summary = summary;
        this.location = location;
        this.description = description;
        this.startMillis = startMillis;
        this.endMillis = endMillis;
        this.timeZoneId = timeZoneId;
        this.sourceId = sourceId;
    }
}