package com.koalified.Data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.koalified.Models.CalendarEvent;

import java.util.List;

@Dao
public interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events ORDER BY startMillis")
    List<CalendarEvent> getAll();

    @Query("DELETE FROM calendar_events WHERE sourceId = :sourceId")
    void deleteForSource(String sourceId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<CalendarEvent> events);
}