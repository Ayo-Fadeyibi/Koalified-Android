package com.koalified.Data;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.koalified.Importing.ImporterICS;
import com.koalified.Models.CalendarEvent;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Performs calendar persistence and import work off the main thread.
 */
public final class CalendarEventRepository {
    private static volatile CalendarEventRepository instance;

    private final Context applicationContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private CalendarEventRepository(Context context) {
        applicationContext = context.getApplicationContext();
    }

    public static CalendarEventRepository get(Context context) {
        if (instance == null) {
            synchronized (CalendarEventRepository.class) {
                if (instance == null) {
                    instance = new CalendarEventRepository(context);
                }
            }
        }
        return instance;
    }

    public void loadAll(@NonNull Callback callback) {
        executor.execute(() -> {
            try {
                List<CalendarEvent> events = DatabaseProvider.get(applicationContext)
                        .calendarEventDao()
                        .getAll();
                deliverSuccess(callback, events);
            } catch (RuntimeException exception) {
                deliverError(callback, exception);
            }
        });
    }

    private void deliverSuccess(Callback callback, List<CalendarEvent> events) {
        mainHandler.post(() -> callback.onSuccess(events));
    }

    private void deliverError(Callback callback, Exception exception) {
        String message = exception.getMessage();
        String error = message == null || message.isBlank()
                ? "An unexpected calendar error occurred"
                : message;
        mainHandler.post(() -> callback.onError(error));
    }

    public void importFromUri(@NonNull Uri uri, @NonNull Callback callback) {
        executor.execute(() -> {
            try {
                deliverSuccess(callback, ImporterICS.importFromUri(applicationContext, uri));
            } catch (IOException | RuntimeException exception) {
                deliverError(callback, exception);
            }
        });
    }

    public void importFromUrl(@NonNull String url, @NonNull Callback callback) {
        executor.execute(() -> {
            try {
                deliverSuccess(callback, ImporterICS.importFromUrl(applicationContext, url));
            } catch (IOException | RuntimeException exception) {
                deliverError(callback, exception);
            }
        });
    }

    public interface Callback {
        void onSuccess(List<CalendarEvent> events);

        void onError(String message);
    }
}