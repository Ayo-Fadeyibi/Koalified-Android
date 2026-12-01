package com.koalified.Importing;

import android.content.Context;
import android.net.Uri;

import com.koalified.Data.AppDatabase;
import com.koalified.Data.DatabaseProvider;
import com.koalified.Models.CalendarEvent;
import com.koalified.Parsing.IcsEventParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ImporterICS {
    private static final List<CalendarEvent> importedEvents =
            Collections.synchronizedList(new ArrayList<>());

    private ImporterICS() {
    }

    public static List<CalendarEvent> importFromUri(
            Context context,
            Uri uri
    ) throws IOException {
        if (context == null || uri == null) {
            throw new IOException("A calendar file is required");
        }

        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Could not open selected calendar file");
            }
            List<CalendarEvent> events = IcsEventParser.parse(input);
            return replaceImportedEvents(context, "file:" + uri, events);

        }
    }

    private static List<CalendarEvent> replaceImportedEvents(
            Context context,
            String sourceId,
            List<CalendarEvent> parsedEvents
    ) {
        List<CalendarEvent> events = new ArrayList<>(parsedEvents.size());

        for (CalendarEvent event : parsedEvents) {
            if (event.uid == null || event.uid.isBlank()) {
                continue;
            }

            event.sourceId = sourceId;
            event.key = sourceId + "|" + event.uid;
            events.add(event);
        }

        AppDatabase database = DatabaseProvider.get(context);

        database.runInTransaction(() -> {
            database.calendarEventDao().deleteForSource(sourceId);
            database.calendarEventDao().insertAll(events);
        });

        synchronized (importedEvents) {
            importedEvents.clear();
            importedEvents.addAll(events);
            return List.copyOf(importedEvents);
        }
    }

    public static List<CalendarEvent> importFromUrl(Context context, String calendarUrl) throws IOException {
        if (calendarUrl == null || calendarUrl.trim().isEmpty()) {
            throw new IOException("A calendar URL is required");
        }

        String value = calendarUrl.trim();
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid calendar URL", exception);
        }

        if (!"http".equalsIgnoreCase(uri.getScheme())
                && !"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IOException("Calendar URL must use HTTP or HTTPS");
        }

        HttpURLConnection connection = null;
        try {
            URL url = uri.toURL();
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(30_000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "text/calendar,text/plain");

            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Calendar download failed: HTTP " + responseCode);
            }

            try (InputStream input = connection.getInputStream()) {
                return replaceImportedEvents(
                        context,
                        uri.toString(),
                        IcsEventParser.parse(input)
                );
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }


        }
    }

    public static List<CalendarEvent> getImportedEvents() {
        synchronized (importedEvents) {
            return List.copyOf(importedEvents);
        }
    }
}