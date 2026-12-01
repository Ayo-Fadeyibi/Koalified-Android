package com.koalified.Data;

import androidx.room.Database;
import androidx.room.RoomDatabase;

import com.koalified.Models.CalendarEvent;

@Database(entities = {CalendarEvent.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract CalendarEventDao calendarEventDao();
}