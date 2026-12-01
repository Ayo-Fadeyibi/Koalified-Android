package com.koalified.Fragments;

import android.app.AlertDialog;
import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.koalified.Data.DatabaseProvider;
import com.koalified.Importing.ImporterICS;
import com.koalified.Models.CalendarEvent;
import com.koalified.R;
import com.koalified.databinding.FragmentTodayBinding;

import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TodayFragment extends Fragment {
    private final ExecutorService importExecutor =
            Executors.newSingleThreadExecutor();
    private FragmentTodayBinding binding;
    private ActivityResultLauncher<String[]> calendarFilePicker;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        calendarFilePicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                this::importCalendarFile
        );

    }

    private void importCalendarFile(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }

        Context context = requireContext().getApplicationContext();
        importExecutor.execute(() -> {
            try {
                List<CalendarEvent> events = ImporterICS.importFromUri(context, uri);
                showImportResult(events.size() + " calendar events imported", events);

            } catch (IOException | RuntimeException exception) {
                showImportResult("Import failed: " + exception.getMessage(), null);
            }
        });
    }

    private void loadImportedEvents() {
        Context context = requireContext().getApplicationContext();
        importExecutor.execute(() -> {
            try {
                List<CalendarEvent> events = DatabaseProvider.get(context)
                        .calendarEventDao()
                        .getAll();
                showImportResult("", events);
            } catch (RuntimeException exception) {
                showImportResult(
                        "Could not load timetable: " + exception.getMessage(),
                        null
                );
            }
        });
    }

    @Nullable
    private CalendarEvent getCurrentEvent(List<CalendarEvent> events, long nowMillis) {
        for (CalendarEvent event : events) {
            if (event.startMillis <= nowMillis && nowMillis < event.endMillis) {
                return event;
            }
        }
        return null;
    }

    @Nullable
    private CalendarEvent getUpcomingEvent(List<CalendarEvent> events, long nowMillis) {
        CalendarEvent upcomingEvent = null;
        for (CalendarEvent event : events) {
            if (event.startMillis > nowMillis
                    && (upcomingEvent == null
                    || event.startMillis < upcomingEvent.startMillis)) {
                upcomingEvent = event;
            }
        }
        return upcomingEvent;
    }

    private void showImportResult(String message, @Nullable List<CalendarEvent> events) {
        Activity activity = getActivity();
        if (activity == null) {
            return;
        }
        activity.runOnUiThread(() -> {
            if (!isAdded() || binding == null) {
                return;
            }
            if (events != null) {
                bindEvents(events);
            }
            if (!message.isEmpty()) {
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bindEvents(List<CalendarEvent> events) {
        binding.setImportedTimetable(!events.isEmpty());
        long nowMillis = System.currentTimeMillis();
        CalendarEvent currentEvent = getCurrentEvent(events, nowMillis);
        CalendarEvent upcomingEvent = getUpcomingEvent(events, nowMillis);

        binding.setCurrentClassName(eventSummary(currentEvent, "No class in progress"));
        binding.setCurrentLocation(eventField(currentEvent == null ? null : currentEvent.location));
        binding.setCurrentDescription(eventField(
                currentEvent == null ? null : currentEvent.description
        ));
        binding.setCurrentTime(formatEventTime(currentEvent));
        binding.setUpcomingClassName(eventSummary(upcomingEvent, "No more classes today"));
        binding.setUpcomingLocation(eventField(
                upcomingEvent == null ? null : upcomingEvent.location
        ));
        binding.setUpcomingDescription(eventField(
                upcomingEvent == null ? null : upcomingEvent.description
        ));
        binding.setUpcomingTime(formatEventTime(upcomingEvent));
    }

    private String eventSummary(@Nullable CalendarEvent event, String fallback) {
        return event == null || event.summary == null || event.summary.isBlank()
                ? fallback
                : event.summary;
    }

    private String eventField(@Nullable String value) {
        return value == null ? "" : value;
    }

    private String formatEventTime(@Nullable CalendarEvent event) {
        if (event == null) {
            return "";
        }
        return android.text.format.DateFormat.getTimeFormat(requireContext())
                .format(new Date(event.startMillis))
                + " - "
                + android.text.format.DateFormat.getTimeFormat(requireContext())
                .format(new Date(event.endMillis));
    }

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentTodayBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);

        binding.setImportedTimetable(false);
        View importTimetable = view.findViewById(R.id.action_today_import_timetable);
        View addClass = view.findViewById(R.id.action_today_add_class);

        importTimetable.setOnClickListener(v -> showImportOptions());

        addClass.setOnClickListener(v -> openFragment(new TimetableFragment()));
        loadImportedEvents();
    }

    private void showImportOptions() {
        String[] options = {"Choose .ics file", "Import from calendar URL"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Import timetable")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        calendarFilePicker.launch(
                                new String[]{"text/calendar", "application/ics",
                                        "application/octet-stream"}
                        );
                    } else {
                        showUrlImportDialog();
                    }
                })
                .show();
    }

    private void openFragment(Fragment fragment) {
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.home_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void showUrlImportDialog() {
        EditText input = new EditText(requireContext());
        input.setHint("https://...");
        input.setSingleLine(true);

        new AlertDialog.Builder(requireContext())
                .setTitle("Calendar URL")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import", (dialog, which) ->
                        importCalendarUrl(input.getText().toString())
                )
                .show();
    }

    private void importCalendarUrl(String url) {
        Context context = requireContext().getApplicationContext();
        importExecutor.execute(() -> {
            try {
                List<CalendarEvent> events = ImporterICS.importFromUrl(context, url);
                showImportResult(events.size() + " calendar events imported", events);
            } catch (IOException | RuntimeException exception) {
                showImportResult("Import failed: " + exception.getMessage(), null);
            }
        });
    }

    @Override
    public void onDestroy() {
        importExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}