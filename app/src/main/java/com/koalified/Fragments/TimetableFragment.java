package com.koalified.Fragments;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.koalified.Data.CalendarEventRepository;
import com.koalified.Models.CalendarEvent;
import com.koalified.R;
import com.koalified.Views.CalendarGridView;
import com.koalified.Views.CalendarImportUi;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TimetableFragment extends Fragment {
    private static final String STATE_ANCHOR = "timetable_anchor";
    private static final String STATE_DAY_MODE = "timetable_day_mode";

    private final Calendar anchor = Calendar.getInstance();
    private final List<CalendarEvent> events = new ArrayList<>();

    private CalendarImportUi calendarImportUi;
    private boolean dayMode;
    private TextView dateTitle;
    private LinearLayout dayStrip;
    private LinearLayout emptyState;
    private View calendarControls;
    private HorizontalScrollView gridScroller;
    private FrameLayout gridContainer;
    private CalendarGridView calendarGrid;

    private static Calendar startOfWeek(Calendar date) {
        Calendar result = (Calendar) date.clone();
        result.setFirstDayOfWeek(Calendar.MONDAY);
        result.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        result.set(Calendar.HOUR_OF_DAY, 0);
        result.set(Calendar.MINUTE, 0);
        result.set(Calendar.SECOND, 0);
        result.set(Calendar.MILLISECOND, 0);
        return result;
    }

    private static boolean sameDay(Calendar first, Calendar second) {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            anchor.setTimeInMillis(savedInstanceState.getLong(STATE_ANCHOR, System.currentTimeMillis()));
            dayMode = savedInstanceState.getBoolean(STATE_DAY_MODE, false);
        }
        calendarImportUi = new CalendarImportUi(
                this,
                this::importCalendarFile,
                this::importCalendarUrl
        );
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_timetable, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        dateTitle = view.findViewById(R.id.timetable_date_title);
        dayStrip = view.findViewById(R.id.timetable_day_strip);
        emptyState = view.findViewById(R.id.timetable_empty_state);
        calendarControls = view.findViewById(R.id.timetable_calendar_controls);
        gridScroller = view.findViewById(R.id.timetable_grid_scroller);
        gridContainer = view.findViewById(R.id.timetable_grid_container);

        view.findViewById(R.id.timetable_previous).setOnClickListener(v -> moveDate(-1));
        view.findViewById(R.id.timetable_next).setOnClickListener(v -> moveDate(1));
        dateTitle.setOnClickListener(v -> showDatePicker());
        view.findViewById(R.id.timetable_today).setOnClickListener(v -> {
            anchor.setTimeInMillis(System.currentTimeMillis());
            updateCalendarView();
        });
        view.findViewById(R.id.timetable_week_mode).setOnClickListener(v -> setDayMode(false));
        view.findViewById(R.id.timetable_day_mode).setOnClickListener(v -> setDayMode(true));
        view.findViewById(R.id.timetable_import)
                .setOnClickListener(v -> calendarImportUi.showOptions());
        view.findViewById(R.id.timetable_empty_import)
                .setOnClickListener(v -> calendarImportUi.showOptions());

        calendarGrid = new CalendarGridView(requireContext());
        calendarGrid.setOnEventClickListener(this::showEventDetails);
        gridContainer.addView(
                calendarGrid,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );
        loadEvents();
    }

    private void loadEvents() {
        CalendarEventRepository.get(requireContext()).loadAll(
                new CalendarEventRepository.Callback() {
                    @Override
                    public void onSuccess(List<CalendarEvent> loaded) {
                        showEvents(loaded);
                    }

                    @Override
                    public void onError(String message) {
                        showMessage("Could not load timetable: " + message);
                    }
                }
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
            public void onSuccess(List<CalendarEvent> imported) {
                showMessage(imported.size() + " calendar events imported");
                loadEvents();
            }

            @Override
            public void onError(String message) {
                showMessage("Import failed: " + message);
            }
        };
    }

    private void showEvents(List<CalendarEvent> loaded) {
        if (getActivity() == null) {
            return;
        }
        requireActivity().runOnUiThread(() -> {
            if (!isAdded() || getView() == null) {
                return;
            }
            events.clear();
            events.addAll(loaded);
            boolean hasEvents = !events.isEmpty();
            emptyState.setVisibility(hasEvents ? View.GONE : View.VISIBLE);
            calendarControls.setVisibility(hasEvents ? View.VISIBLE : View.GONE);
            gridScroller.setVisibility(hasEvents ? View.VISIBLE : View.GONE);
            updateCalendarView();
        });
    }

    private void updateCalendarView() {
        if (dateTitle == null || calendarGrid == null) {
            return;
        }

        dateTitle.setText(getDateTitle());
        dayStrip.setVisibility(dayMode ? View.VISIBLE : View.GONE);
        Button weekButton = requireView().findViewById(R.id.timetable_week_mode);
        Button dayButton = requireView().findViewById(R.id.timetable_day_mode);
        weekButton.setBackgroundTintList(getResources().getColorStateList(
                dayMode ? R.color.card_surface : R.color.brand_mint,
                requireContext().getTheme()
        ));
        dayButton.setBackgroundTintList(getResources().getColorStateList(
                dayMode ? R.color.brand_mint : R.color.card_surface,
                requireContext().getTheme()
        ));

        updateDayStrip();
        calendarGrid.setCalendar(events, anchor, dayMode);
    }

    private void updateDayStrip() {
        dayStrip.removeAllViews();
        Calendar monday = startOfWeek(anchor);
        SimpleDateFormat weekdayFormat = new SimpleDateFormat("EEE", Locale.getDefault());
        SimpleDateFormat dayFormat = new SimpleDateFormat("d", Locale.getDefault());

        for (int offset = 0; offset < 7; offset++) {
            Calendar day = (Calendar) monday.clone();
            day.add(Calendar.DAY_OF_YEAR, offset);
            boolean selected = sameDay(day, anchor);
            boolean hasEvents = hasEventsOn(day);

            TextView dayButton = new TextView(requireContext());
            String label = weekdayFormat.format(day.getTime()).toUpperCase(Locale.getDefault())
                    + "\n" + dayFormat.format(day.getTime())
                    + (hasEvents ? "\n•" : "");
            dayButton.setText(label);
            dayButton.setTextSize(12);
            dayButton.setGravity(android.view.Gravity.CENTER);
            dayButton.setTextColor(getResources().getColor(
                    selected ? R.color.text_on_mint : R.color.text_primary,
                    requireContext().getTheme()
            ));
            dayButton.setBackgroundResource(
                    selected ? R.drawable.mint_pill : android.R.color.transparent
            );
            dayButton.setPadding(2, 8, 2, 8);
            dayButton.setOnClickListener(v -> {
                anchor.setTimeInMillis(day.getTimeInMillis());
                updateCalendarView();
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
            );
            dayStrip.addView(dayButton, params);
        }
    }

    private String getDateTitle() {
        if (dayMode) {
            return new SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
                    .format(anchor.getTime());
        }
        Calendar start = startOfWeek(anchor);
        Calendar end = (Calendar) start.clone();
        Calendar saturday = (Calendar) start.clone();
        saturday.add(Calendar.DAY_OF_YEAR, 5);
        Calendar sunday = (Calendar) start.clone();
        sunday.add(Calendar.DAY_OF_YEAR, 6);
        end.add(Calendar.DAY_OF_YEAR,
                hasEventsOn(saturday) || hasEventsOn(sunday) ? 6 : 4);
        String startMonth = new SimpleDateFormat("MMM", Locale.getDefault()).format(start.getTime());
        String endMonth = new SimpleDateFormat("MMM", Locale.getDefault()).format(end.getTime());
        if (start.get(Calendar.MONTH) == end.get(Calendar.MONTH)
                && start.get(Calendar.YEAR) == end.get(Calendar.YEAR)) {
            return startMonth + " " + start.get(Calendar.DAY_OF_MONTH)
                    + " – " + end.get(Calendar.DAY_OF_MONTH)
                    + ", " + end.get(Calendar.YEAR);
        }
        return new SimpleDateFormat("MMM d", Locale.getDefault()).format(start.getTime())
                + " – "
                + new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(end.getTime());
    }

    private void moveDate(int direction) {
        anchor.add(Calendar.DAY_OF_YEAR, direction * (dayMode ? 1 : 7));
        updateCalendarView();
    }

    private void setDayMode(boolean enabled) {
        dayMode = enabled;
        updateCalendarView();
    }

    private void showDatePicker() {
        new DatePickerDialog(
                requireContext(),
                (picker, year, month, dayOfMonth) -> {
                    anchor.set(year, month, dayOfMonth);
                    updateCalendarView();
                },
                anchor.get(Calendar.YEAR),
                anchor.get(Calendar.MONTH),
                anchor.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void showEventDetails(CalendarEvent event) {
        String date = android.text.format.DateFormat.getMediumDateFormat(requireContext())
                .format(new Date(event.startMillis));
        String time = android.text.format.DateFormat.getTimeFormat(requireContext())
                .format(new Date(event.startMillis))
                + " – "
                + android.text.format.DateFormat.getTimeFormat(requireContext())
                .format(new Date(event.endMillis));
        StringBuilder details = new StringBuilder(date).append("\n").append(time);
        if (event.location != null && !event.location.isBlank()) {
            details.append("\n\n").append(event.location);
        }
        if (event.description != null && !event.description.isBlank()) {
            details.append("\n\n").append(event.description);
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(event.summary == null || event.summary.isBlank()
                        ? "Class" : event.summary)
                .setMessage(details.toString())
                .setPositiveButton("Close", null)
                .show();
    }

    private void showMessage(String message) {
        if (getActivity() == null) {
            return;
        }
        requireActivity().runOnUiThread(() -> {
            if (isAdded()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean hasEventsOn(Calendar day) {
        for (CalendarEvent event : events) {
            Calendar eventDay = Calendar.getInstance();
            eventDay.setTimeInMillis(event.startMillis);
            if (sameDay(eventDay, day)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_ANCHOR, anchor.getTimeInMillis());
        outState.putBoolean(STATE_DAY_MODE, dayMode);
    }

    @Override
    public void onDestroyView() {
        dateTitle = null;
        dayStrip = null;
        emptyState = null;
        calendarControls = null;
        gridScroller = null;
        gridContainer = null;
        calendarGrid = null;
        super.onDestroyView();
    }
}