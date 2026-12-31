package com.koalified.Fragments;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.koalified.Data.CalendarEventRepository;
import com.koalified.Models.CalendarEvent;
import com.koalified.R;
import com.koalified.Views.CalendarImportUi;
import com.koalified.databinding.FragmentTodayBinding;

import java.util.Date;
import java.util.List;

public class TodayFragment extends Fragment {
    private FragmentTodayBinding binding;
    private CalendarImportUi calendarImportUi;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        calendarImportUi = new CalendarImportUi(
                this,
                this::importCalendarFile,
                this::importCalendarUrl
        );
    }

    private void importCalendarFile(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        CalendarEventRepository.get(requireContext()).importFromUri(
                uri,
                importCallback()
        );
    }

    private void importCalendarUrl(String url) {
        CalendarEventRepository.get(requireContext()).importFromUrl(
                url,
                importCallback()
        );
    }

    private CalendarEventRepository.Callback importCallback() {
        return new CalendarEventRepository.Callback() {
            @Override
            public void onSuccess(List<CalendarEvent> events) {
                showImportResult(events.size() + " calendar events imported", events);
            }

            @Override
            public void onError(String message) {
                showImportResult("Import failed: " + message, null);
            }
        };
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

        importTimetable.setOnClickListener(v -> calendarImportUi.showOptions());

        addClass.setOnClickListener(v -> openFragment(new TimetableFragment()));
        loadImportedEvents();
    }

    private void openFragment(Fragment fragment) {
        getParentFragmentManager()
                .beginTransaction()
                .replace(R.id.home_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void loadImportedEvents() {
        CalendarEventRepository.get(requireContext()).loadAll(
                new CalendarEventRepository.Callback() {
                    @Override
                    public void onSuccess(List<CalendarEvent> events) {
                        showImportResult("", events);
                    }

                    @Override
                    public void onError(String message) {
                        showImportResult("Could not load timetable: " + message, null);
                    }
                }
        );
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
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}