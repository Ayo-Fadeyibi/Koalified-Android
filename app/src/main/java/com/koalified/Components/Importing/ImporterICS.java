package com.koalified.Components.Importing;

import android.content.ContentResolver;
import android.net.Uri;

import com.koalified.Components.Parsing.IcsEventParser;
import com.koalified.Models.CalendarEvent;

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
            ContentResolver contentResolver,
            Uri uri
    ) throws IOException {
        if (contentResolver == null || uri == null) {
            throw new IOException("A calendar file is required");
        }

        try (InputStream input = contentResolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Could not open selected calendar file");
            }
            return replaceImportedEvents(IcsEventParser.parse(input));
        }
    }

    private static List<CalendarEvent> replaceImportedEvents(List<CalendarEvent> events) {
        synchronized (importedEvents) {
            importedEvents.clear();
            importedEvents.addAll(events);
            return List.copyOf(importedEvents);
        }
    }

    public static List<CalendarEvent> importFromUrl(String calendarUrl) throws IOException {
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
                return replaceImportedEvents(IcsEventParser.parse(input));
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