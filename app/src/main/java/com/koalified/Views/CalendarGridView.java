package com.koalified.Views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.koalified.Models.CalendarEvent;
import com.koalified.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** A scrollable week/day timeline styled to match the iOS timetable grid. */
public class CalendarGridView extends View {
    private static final int[] EVENT_COLORS = {
            R.color.tint_mint,
            R.color.tint_lavender,
            R.color.tint_amber,
            R.color.teal_fill,
            R.color.lavender_fill
    };
    private static final int[] EVENT_ACCENTS = {
            R.color.brand_mint,
            R.color.ink,
            R.color.text_secondary,
            R.color.ink_secondary,
            R.color.ink
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final List<CalendarEvent> events = new ArrayList<>();
    private final List<EventHit> eventHits = new ArrayList<>();
    private Calendar anchor = Calendar.getInstance();
    private boolean dayMode;
    private int firstHour = 9;
    private int lastHour = 17;
    private float timeColumnWidth;
    private float dayColumnWidth;
    private float headerHeight;
    private float rowHeight;
    private CalendarEvent touchedEvent;
    private OnEventClickListener onEventClickListener;

    public CalendarGridView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        timeColumnWidth = dp(54);
        dayColumnWidth = dp(106);
        headerHeight = dp(52);
        rowHeight = dp(58);
        setClickable(true);
    }

    public void setCalendar(List<CalendarEvent> newEvents, Calendar selectedDate, boolean showDay) {
        events.clear();
        events.addAll(newEvents);
        anchor = (Calendar) selectedDate.clone();
        dayMode = showDay;
        updateTimeRange();
        requestLayout();
        invalidate();
    }

    public void setOnEventClickListener(@Nullable OnEventClickListener listener) {
        onEventClickListener = listener;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        List<Calendar> days = displayedDays();
        int desiredWidth = Math.round(timeColumnWidth + dayColumnWidth * days.size());
        int desiredHeight = Math.round(headerHeight + rowHeight * (lastHour - firstHour));
        setMeasuredDimension(
                resolveSize(desiredWidth, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec)
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        eventHits.clear();
        List<Calendar> days = displayedDays();
        float gridBottom = headerHeight + rowHeight * (lastHour - firstHour);

        paint.setColor(getColor(R.color.card_surface));
        canvas.drawRect(0, 0, getWidth(), gridBottom, paint);

        for (int column = 0; column < days.size(); column++) {
            Calendar day = days.get(column);
            float left = timeColumnWidth + dayColumnWidth * column;
            boolean isToday = sameDay(day, Calendar.getInstance());

            if (isToday) {
                paint.setColor(getColor(R.color.tint_mint));
                canvas.drawRect(left, headerHeight, left + dayColumnWidth, gridBottom, paint);
            }

            paint.setColor(getColor(R.color.card_surface));
            canvas.drawRect(left, 0, left + dayColumnWidth, headerHeight, paint);

            paint.setColor(isToday ? getColor(R.color.brand_mint) : getColor(R.color.text_secondary));
            paint.setTextSize(dp(11));
            paint.setTypeface(android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD
            ));
            String weekday = new SimpleDateFormat("EEE", Locale.getDefault())
                    .format(day.getTime()).toUpperCase(Locale.getDefault());
            drawCenteredText(canvas, weekday, left, dp(20), dayColumnWidth);

            paint.setColor(isToday ? getColor(R.color.brand_mint) : getColor(R.color.text_primary));
            paint.setTextSize(dp(18));
            drawCenteredText(canvas, String.valueOf(day.get(Calendar.DAY_OF_MONTH)),
                    left, dp(43), dayColumnWidth);
        }

        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(dp(11));
        paint.setColor(getColor(R.color.text_secondary));
        for (int hour = firstHour; hour < lastHour; hour++) {
            float y = headerHeight + rowHeight * (hour - firstHour);
            paint.setColor(getColor(R.color.ink_border));
            paint.setStrokeWidth(dp(0.7f));
            canvas.drawLine(timeColumnWidth, y, getWidth(), y, paint);
            canvas.drawLine(timeColumnWidth - dp(4), y, timeColumnWidth, y, paint);
            paint.setColor(getColor(R.color.text_secondary));
            paint.setTextSize(dp(11));
            canvas.drawText(hour + ":00", dp(2), y + dp(4), paint);
        }

        paint.setColor(getColor(R.color.ink_border));
        paint.setStrokeWidth(dp(1));
        canvas.drawLine(timeColumnWidth, headerHeight, timeColumnWidth, gridBottom, paint);
        for (int column = 0; column <= days.size(); column++) {
            float x = timeColumnWidth + dayColumnWidth * column;
            canvas.drawLine(x, 0, x, gridBottom, paint);
        }
        canvas.drawRect(0, 0, getWidth(), gridBottom, paint);

        for (int column = 0; column < days.size(); column++) {
            drawEventsForDay(canvas, days.get(column), column);
        }
    }

    private void drawEventsForDay(Canvas canvas, Calendar day, int column) {
        List<CalendarEvent> dayEvents = eventsForDay(day);
        Collections.sort(dayEvents, (first, second) -> {
            int startComparison = Long.compare(first.startMillis, second.startMillis);
            return startComparison != 0
                    ? startComparison
                    : Long.compare(second.endMillis, first.endMillis);
        });
        List<EventPlacement> placements = new ArrayList<>();
        int index = 0;
        while (index < dayEvents.size()) {
            List<Long> laneEnds = new ArrayList<>();
            List<EventPlacement> cluster = new ArrayList<>();
            long clusterEnd = Long.MIN_VALUE;

            while (index < dayEvents.size()) {
                CalendarEvent event = dayEvents.get(index);
                if (!cluster.isEmpty() && event.startMillis >= clusterEnd) {
                    break;
                }

                int lane = 0;
                while (lane < laneEnds.size() && laneEnds.get(lane) > event.startMillis) {
                    lane++;
                }
                if (lane == laneEnds.size()) {
                    laneEnds.add(event.endMillis);
                } else {
                    laneEnds.set(lane, event.endMillis);
                }
                cluster.add(new EventPlacement(event, lane, 1));
                clusterEnd = Math.max(clusterEnd, event.endMillis);
                index++;
            }

            for (EventPlacement placement : cluster) {
                placements.add(new EventPlacement(
                        placement.event, placement.lane, laneEnds.size()
                ));
            }
        }

        float availableWidth = dayColumnWidth - dp(8);
        float columnLeft = timeColumnWidth + dayColumnWidth * column + dp(4);
        long timelineStart = startOfDay(day).getTimeInMillis() + firstHour * 60L * 60L * 1000L;
        long timelineEnd = startOfDay(day).getTimeInMillis() + lastHour * 60L * 60L * 1000L;

        for (EventPlacement placement : placements) {
            CalendarEvent event = placement.event;
            long eventStart = Math.max(event.startMillis, timelineStart);
            long eventEnd = Math.min(event.endMillis, timelineEnd);
            if (eventEnd <= eventStart) {
                eventEnd = Math.min(timelineEnd, eventStart + 30L * 60L * 1000L);
            }
            float top = headerHeight
                    + ((eventStart - timelineStart) / (60f * 60f * 1000f)) * rowHeight + dp(2);
            float bottom = headerHeight
                    + ((eventEnd - timelineStart) / (60f * 60f * 1000f)) * rowHeight - dp(2);
            bottom = Math.max(top + dp(24), bottom);

            float laneWidth = availableWidth / placement.laneCount;
            float left = columnLeft + laneWidth * placement.lane;
            RectF bounds = new RectF(left, top, left + laneWidth - dp(2), bottom);
            int paletteIndex = Math.floorMod(
                    event.summary == null ? 0 : event.summary.hashCode(),
                    EVENT_COLORS.length
            );
            paint.setColor(getColor(EVENT_COLORS[paletteIndex]));
            canvas.drawRoundRect(bounds, dp(7), dp(7), paint);

            paint.setColor(getColor(EVENT_ACCENTS[paletteIndex]));
            RectF accent = new RectF(bounds.left, bounds.top, bounds.left + dp(4), bounds.bottom);
            canvas.drawRoundRect(accent, dp(3), dp(3), paint);

            paint.setColor(getColor(R.color.ink_border));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            canvas.drawRoundRect(bounds, dp(7), dp(7), paint);
            paint.setStyle(Paint.Style.FILL);

            canvas.save();
            canvas.clipRect(bounds.left + dp(8), bounds.top + dp(3),
                    bounds.right - dp(3), bounds.bottom - dp(2));
            paint.setColor(android.graphics.Color.rgb(32, 34, 43));
            paint.setTextSize(dp(11));
            paint.setTypeface(android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD
            ));
            String title = event.summary == null || event.summary.isBlank()
                    ? "Class" : event.summary;
            canvas.drawText(title, bounds.left + dp(8), bounds.top + dp(15), paint);
            if (bounds.height() >= dp(42)) {
                paint.setTypeface(android.graphics.Typeface.DEFAULT);
                paint.setTextSize(dp(10));
                String time = formatTime(event.startMillis) + " – " + formatTime(event.endMillis);
                canvas.drawText(time, bounds.left + dp(8), bounds.top + dp(29), paint);
            }
            canvas.restore();
            eventHits.add(new EventHit(bounds, event));
        }
    }

    private List<Calendar> displayedDays() {
        List<Calendar> days = new ArrayList<>();
        if (dayMode) {
            Calendar selected = (Calendar) anchor.clone();
            clearTime(selected);
            days.add(selected);
            dayColumnWidth = dp(246);
            return days;
        }

        Calendar monday = startOfWeek(anchor);
        Calendar saturday = (Calendar) monday.clone();
        saturday.add(Calendar.DAY_OF_YEAR, 5);
        Calendar sunday = (Calendar) monday.clone();
        sunday.add(Calendar.DAY_OF_YEAR, 6);
        boolean weekendEvents = !eventsForDay(saturday).isEmpty() || !eventsForDay(sunday).isEmpty();
        int count = weekendEvents ? 7 : 5;
        dayColumnWidth = dp(106);
        for (int offset = 0; offset < count; offset++) {
            Calendar day = (Calendar) monday.clone();
            day.add(Calendar.DAY_OF_YEAR, offset);
            days.add(day);
        }
        return days;
    }

    private void updateTimeRange() {
        List<Calendar> days = displayedDays();
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        for (Calendar day : days) {
            for (CalendarEvent event : eventsForDay(day)) {
                Calendar start = Calendar.getInstance();
                start.setTimeInMillis(event.startMillis);
                Calendar end = Calendar.getInstance();
                end.setTimeInMillis(event.endMillis);
                first = Math.min(first, start.get(Calendar.HOUR_OF_DAY));
                int endHour = end.get(Calendar.HOUR_OF_DAY);
                if (end.get(Calendar.MINUTE) > 0 || end.get(Calendar.SECOND) > 0) {
                    endHour++;
                } else if (!sameDay(start, end) && endHour == 0) {
                    endHour = 24;
                }
                last = Math.max(last, endHour);
            }
        }

        if (first == Long.MAX_VALUE) {
            firstHour = 9;
            lastHour = 17;
        } else {
            firstHour = (int) Math.max(0, Math.min(23, first));
            lastHour = (int) Math.max(firstHour + 1, Math.min(24, last));
        }
    }

    private List<CalendarEvent> eventsForDay(Calendar day) {
        List<CalendarEvent> result = new ArrayList<>();
        for (CalendarEvent event : events) {
            Calendar eventDay = Calendar.getInstance();
            eventDay.setTimeInMillis(event.startMillis);
            if (sameDay(eventDay, day)) {
                result.add(event);
            }
        }
        return result;
    }

    private static Calendar startOfWeek(Calendar date) {
        Calendar monday = (Calendar) date.clone();
        monday.setFirstDayOfWeek(Calendar.MONDAY);
        monday.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        clearTime(monday);
        return monday;
    }

    private static Calendar startOfDay(Calendar date) {
        Calendar result = (Calendar) date.clone();
        clearTime(result);
        return result;
    }

    private static void clearTime(Calendar date) {
        date.set(Calendar.HOUR_OF_DAY, 0);
        date.set(Calendar.MINUTE, 0);
        date.set(Calendar.SECOND, 0);
        date.set(Calendar.MILLISECOND, 0);
    }

    private static boolean sameDay(Calendar first, Calendar second) {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    private String formatTime(long timeMillis) {
        return android.text.format.DateFormat.getTimeFormat(getContext())
                .format(new Date(timeMillis));
    }

    private int getColor(int colorResource) {
        return getResources().getColor(colorResource, getContext().getTheme());
    }

    private void drawCenteredText(Canvas canvas, String text, float columnLeft, float y, float width) {
        float textWidth = paint.measureText(text);
        canvas.drawText(text, columnLeft + (width - textWidth) / 2f, y, paint);
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            for (int index = eventHits.size() - 1; index >= 0; index--) {
                EventHit hit = eventHits.get(index);
                if (hit.bounds.contains(event.getX(), event.getY())) {
                    touchedEvent = hit.event;
                    performClick();
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        if (touchedEvent != null && onEventClickListener != null) {
            onEventClickListener.onEventClick(touchedEvent);
        }
        return true;
    }

    public interface OnEventClickListener {
        void onEventClick(CalendarEvent event);
    }

    private static final class EventPlacement {
        final CalendarEvent event;
        final int lane;
        final int laneCount;

        EventPlacement(CalendarEvent event, int lane, int laneCount) {
            this.event = event;
            this.lane = lane;
            this.laneCount = laneCount;
        }
    }

    private static final class EventHit {
        final RectF bounds;
        final CalendarEvent event;

        EventHit(RectF bounds, CalendarEvent event) {
            this.bounds = bounds;
            this.event = event;
        }
    }
}