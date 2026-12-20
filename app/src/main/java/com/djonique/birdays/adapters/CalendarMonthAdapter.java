/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import com.djonique.birdays.R;
import com.djonique.birdays.models.Person;
import com.djonique.birdays.utils.BirthdayCalendar;
import com.djonique.birdays.utils.Utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Collections;
import java.util.List;

/**
 * Pages of the month calendar. Each page is a fixed six-by-seven grid; adjacent-month days are
 * dimmed but still tappable so the user can move between months by tapping as well as swiping.
 */
public class CalendarMonthAdapter extends RecyclerView.Adapter<CalendarMonthAdapter.MonthViewHolder> {

    public interface OnDayClickListener {
        void onDayClick(@NonNull LocalDate date);
    }

    private static final String PAYLOAD_BIRTHDAYS = "calendar_birthdays";
    private static final int ROWS = BirthdayCalendar.GRID_SIZE / BirthdayCalendar.DAYS_IN_WEEK;

    private final OnDayClickListener listener;
    private final DayOfWeek firstDayOfWeek;
    private final DateTimeFormatter accessibilityDateFormat;
    private final String hasBirthdaysSuffix;
    private final int colorPrimary;
    private final int colorOnPrimary;
    private final int colorOnSurface;
    private final int colorOnSurfaceVariant;
    private final int colorAdjacentMonth;
    private final int todayStrokeWidth;
    private final ColorStateList primaryStateList;
    private final ColorStateList transparentStateList;
    private final String[] dayLabels = new String[32];

    private BirthdayCalendar.BirthdayLookup birthdayLookup =
            new BirthdayCalendar.BirthdayLookup(Collections.emptyList());
    private LocalDate selectedDate;
    private final LocalDate today;

    public CalendarMonthAdapter(@NonNull Context context,
                                @NonNull DayOfWeek firstDayOfWeek,
                                @NonNull LocalDate selectedDate,
                                @NonNull LocalDate today,
                                @NonNull OnDayClickListener listener) {
        this.firstDayOfWeek = firstDayOfWeek;
        this.selectedDate = selectedDate;
        this.today = today;
        this.listener = listener;
        this.accessibilityDateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(Utils.getAppLocale(context));
        this.hasBirthdaysSuffix = context.getString(R.string.calendar_has_birthdays);
        this.colorPrimary = ContextCompat.getColor(context, R.color.md_theme_primary);
        this.colorOnPrimary = ContextCompat.getColor(context, R.color.md_theme_on_primary);
        this.colorOnSurface = ContextCompat.getColor(context, R.color.md_theme_on_surface);
        this.colorOnSurfaceVariant = ContextCompat.getColor(context, R.color.md_theme_on_surface_variant);
        this.colorAdjacentMonth = ColorUtils.setAlphaComponent(colorOnSurfaceVariant,
                Math.round(255 * 0.45f));
        this.primaryStateList = ColorStateList.valueOf(colorPrimary);
        this.transparentStateList = ColorStateList.valueOf(Color.TRANSPARENT);
        this.todayStrokeWidth = Math.max(1,
                Math.round(1.5f * context.getResources().getDisplayMetrics().density));
        for (int day = 1; day <= 31; day++) {
            dayLabels[day] = String.valueOf(day);
        }
    }

    @Override
    public int getItemCount() {
        return BirthdayCalendar.TOTAL_MONTHS;
    }

    @NonNull
    @Override
    public MonthViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View root = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_calendar_month, parent, false);
        MonthViewHolder holder = new MonthViewHolder(root, parent.getContext());
        for (int i = 0; i < BirthdayCalendar.GRID_SIZE; i++) {
            final int index = i;
            holder.dots[i].setBackgroundTintList(primaryStateList);
            holder.cells[i].setOnClickListener(v -> {
                LocalDate date = holder.dates[index];
                if (date != null) {
                    listener.onDayClick(date);
                }
            });
        }
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull MonthViewHolder holder, int position) {
        bindMonth(holder, position);
    }

    @Override
    public void onBindViewHolder(@NonNull MonthViewHolder holder, int position,
                                 @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_BIRTHDAYS)
                && holder.boundPosition == position) {
            bindBirthdayMarkers(holder, position);
        } else {
            bindMonth(holder, position);
        }
    }

    private void bindMonth(@NonNull MonthViewHolder holder, int position) {
        int year = BirthdayCalendar.yearFor(position);
        int month = BirthdayCalendar.monthFor(position);
        List<LocalDate> dates = BirthdayCalendar.buildMonthDays(year, month, firstDayOfWeek);
        holder.boundPosition = position;

        for (int i = 0; i < BirthdayCalendar.GRID_SIZE; i++) {
            LocalDate date = dates.get(i);
            holder.dates[i] = date;
            TextView dayView = holder.dayViews[i];
            View dot = holder.dots[i];
            View cell = holder.cells[i];

            boolean inMonth = date.getYear() == year && date.getMonthValue() == month + 1;
            boolean selected = date.equals(selectedDate);
            boolean isToday = date.equals(today);
            boolean hasBirthday = birthdayLookup.hasBirthday(date);

            dayView.setText(dayLabels[date.getDayOfMonth()]);

            GradientDrawable bubble = holder.bubbles[i];
            if (selected) {
                bubble.setStroke(0, transparentStateList);
                bubble.setColor(primaryStateList);
                dayView.setTextColor(colorOnPrimary);
            } else {
                bubble.setColor(transparentStateList);
                if (isToday) {
                    bubble.setStroke(todayStrokeWidth, primaryStateList);
                    dayView.setTextColor(colorPrimary);
                } else {
                    bubble.setStroke(0, transparentStateList);
                    dayView.setTextColor(inMonth ? colorOnSurface : colorAdjacentMonth);
                }
            }

            applyBirthdayMarker(dot, hasBirthday, inMonth);
            cell.setContentDescription(describeDate(date, hasBirthday));
        }
    }

    private void bindBirthdayMarkers(@NonNull MonthViewHolder holder, int position) {
        int year = BirthdayCalendar.yearFor(position);
        int month = BirthdayCalendar.monthFor(position) + 1;
        for (int i = 0; i < BirthdayCalendar.GRID_SIZE; i++) {
            LocalDate date = holder.dates[i];
            if (date == null) {
                bindMonth(holder, position);
                return;
            }
            boolean inMonth = date.getYear() == year && date.getMonthValue() == month;
            boolean hasBirthday = birthdayLookup.hasBirthday(date);
            applyBirthdayMarker(holder.dots[i], hasBirthday, inMonth);
            holder.cells[i].setContentDescription(describeDate(date, hasBirthday));
        }
    }

    private void applyBirthdayMarker(@NonNull View dot, boolean hasBirthday, boolean inMonth) {
        if (hasBirthday) {
            dot.setVisibility(View.VISIBLE);
            dot.setAlpha(inMonth ? 1f : 0.5f);
        } else {
            dot.setVisibility(View.INVISIBLE);
        }
    }

    @NonNull
    private String describeDate(@NonNull LocalDate date, boolean hasBirthday) {
        String description = accessibilityDateFormat.format(date);
        if (hasBirthday) {
            description = description + ", " + hasBirthdaysSuffix;
        }
        return description;
    }

    /**
     * Moves the selection highlight; only the old and new month pages are rebound.
     */
    public void setSelectedDate(@NonNull LocalDate date) {
        if (date.equals(selectedDate)) {
            return;
        }
        LocalDate previous = selectedDate;
        selectedDate = date;
        int previousPosition = supportedPosition(previous);
        int newPosition = supportedPosition(date);
        if (previousPosition == newPosition) {
            if (newPosition >= 0) {
                notifyItemChanged(newPosition);
            }
            return;
        }
        if (previousPosition >= 0) {
            notifyItemChanged(previousPosition);
        }
        if (newPosition >= 0) {
            notifyItemChanged(newPosition);
        }
    }

    public void setPersons(@NonNull List<Person> persons) {
        BirthdayCalendar.BirthdayLookup lookup = new BirthdayCalendar.BirthdayLookup(persons);
        if (lookup.equals(birthdayLookup)) {
            return;
        }
        birthdayLookup = lookup;
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_BIRTHDAYS);
    }

    private static int supportedPosition(LocalDate date) {
        if (date == null || !BirthdayCalendar.isSupported(date)) {
            return -1;
        }
        int position = BirthdayCalendar.positionFor(date);
        if (position < 0 || position >= BirthdayCalendar.TOTAL_MONTHS) {
            return -1;
        }
        return position;
    }

    static class MonthViewHolder extends RecyclerView.ViewHolder {

        final View[] cells = new View[BirthdayCalendar.GRID_SIZE];
        final TextView[] dayViews = new TextView[BirthdayCalendar.GRID_SIZE];
        final View[] dots = new View[BirthdayCalendar.GRID_SIZE];
        final LocalDate[] dates = new LocalDate[BirthdayCalendar.GRID_SIZE];
        final GradientDrawable[] bubbles = new GradientDrawable[BirthdayCalendar.GRID_SIZE];
        int boundPosition = RecyclerView.NO_POSITION;

        MonthViewHolder(@NonNull View itemView, @NonNull Context context) {
            super(itemView);
            LinearLayout grid = itemView.findViewById(R.id.layout_calendar_month);
            LayoutInflater inflater = LayoutInflater.from(context);

            for (int rowIndex = 0; rowIndex < ROWS; rowIndex++) {
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                // Weighted rows fill the page exactly; ViewPager2 requires each page to match
                // its own width and height.
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

                for (int column = 0; column < BirthdayCalendar.DAYS_IN_WEEK; column++) {
                    int index = rowIndex * BirthdayCalendar.DAYS_IN_WEEK + column;
                    View cell = inflater.inflate(R.layout.item_calendar_day, row, false);
                    TextView dayView = cell.findViewById(R.id.textview_calendar_day);
                    GradientDrawable bubble = new GradientDrawable();
                    bubble.setShape(GradientDrawable.OVAL);
                    dayView.setBackground(bubble);
                    bubbles[index] = bubble;
                    cells[index] = cell;
                    dayViews[index] = dayView;
                    dots[index] = cell.findViewById(R.id.view_calendar_day_dot);
                    row.addView(cell);
                }
                grid.addView(row);
            }
        }
    }
}
