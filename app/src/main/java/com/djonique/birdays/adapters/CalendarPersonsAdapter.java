/*
 * Copyright 2017-2026 Evgenii Timofeev
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.djonique.birdays.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.djonique.birdays.R;
import com.djonique.birdays.models.Person;
import com.djonique.birdays.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * People whose birthday falls on the selected calendar day.
 */
public class CalendarPersonsAdapter extends RecyclerView.Adapter<CalendarPersonsAdapter.PersonViewHolder> {

    public interface OnPersonClickListener {
        void onPersonClick(@NonNull Person person);
    }

    private final List<Person> persons = new ArrayList<>();
    private final OnPersonClickListener listener;
    private final ColorStateList[] ageCircleColors = new ColorStateList[8];
    private String displayedAge = "0";

    public CalendarPersonsAdapter(@NonNull Context context,
                                  @NonNull String displayedAge,
                                  @NonNull OnPersonClickListener listener) {
        this.displayedAge = displayedAge;
        this.listener = listener;
        int[] colorResources = {
                R.color.age1, R.color.age2, R.color.age3, R.color.age4,
                R.color.age5, R.color.age6, R.color.age7, R.color.age8
        };
        for (int i = 0; i < colorResources.length; i++) {
            ageCircleColors[i] = ColorStateList.valueOf(
                    ContextCompat.getColor(context, colorResources[i]));
        }
    }

    public void submit(@NonNull List<Person> newPersons) {
        List<Person> oldPersons = new ArrayList<>(persons);
        DiffUtil.DiffResult result = DiffUtil.calculateDiff(
                new PersonDiffCallback(oldPersons, newPersons));
        persons.clear();
        persons.addAll(newPersons);
        result.dispatchUpdatesTo(this);
    }

    /**
     * Updates the age badge mode without rebuilding the list from scratch.
     */
    public void setDisplayedAge(@NonNull String displayedAge) {
        if (displayedAge.equals(this.displayedAge)) {
            return;
        }
        this.displayedAge = displayedAge;
        if (!persons.isEmpty()) {
            notifyItemRangeChanged(0, persons.size());
        }
    }

    @Override
    public int getItemCount() {
        return persons.size();
    }

    @NonNull
    @Override
    public PersonViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_calendar_person, parent, false);
        // Rows are separated by a small vertical margin inside the birthdays card.
        if (view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams params) {
            int verticalMargin = parent.getResources()
                    .getDimensionPixelSize(R.dimen.calendar_person_vertical_margin);
            params.topMargin = verticalMargin;
            params.bottomMargin = verticalMargin;
            view.setLayoutParams(params);
        }
        PersonViewHolder holder = new PersonViewHolder(view);
        view.setOnClickListener(v -> {
            Person person = holder.boundPerson;
            if (person != null) {
                listener.onPersonClick(person);
            }
        });
        return holder;
    }

    @Override
    public void onBindViewHolder(@NonNull PersonViewHolder holder, int position) {
        Person person = persons.get(position);
        holder.boundPerson = person;
        holder.tvName.setText(person.getName());

        long birthDate = person.getDate();
        if (person.isYearUnknown()) {
            holder.tvAge.setVisibility(View.GONE);
            holder.tvDate.setText(Utils.getDateWithoutYear(birthDate));
        } else {
            int age = Utils.getDisplayedAge(person, displayedAge);
            if (age >= 0) {
                holder.tvAge.setVisibility(View.VISIBLE);
                holder.tvAge.setText(String.format(Locale.getDefault(), "%d", age));
                if (holder.ageCircle != null) {
                    holder.ageCircle.setColor(ageCircleColor(age));
                }
            } else {
                holder.tvAge.setVisibility(View.GONE);
            }
            holder.tvDate.setText(Utils.getDate(birthDate));
        }
    }

    @NonNull
    private ColorStateList ageCircleColor(int age) {
        int bucket;
        if (age < 10) {
            bucket = 0;
        } else if (age < 20) {
            bucket = 1;
        } else if (age < 30) {
            bucket = 2;
        } else if (age < 40) {
            bucket = 3;
        } else if (age < 50) {
            bucket = 4;
        } else if (age < 60) {
            bucket = 5;
        } else if (age < 70) {
            bucket = 6;
        } else {
            bucket = 7;
        }
        return ageCircleColors[bucket];
    }

    private static final class PersonDiffCallback extends DiffUtil.Callback {

        private final List<Person> oldPersons;
        private final List<Person> newPersons;

        PersonDiffCallback(List<Person> oldPersons, List<Person> newPersons) {
            this.oldPersons = oldPersons;
            this.newPersons = newPersons;
        }

        @Override
        public int getOldListSize() {
            return oldPersons.size();
        }

        @Override
        public int getNewListSize() {
            return newPersons.size();
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            return oldPersons.get(oldItemPosition).getTimeStamp()
                    == newPersons.get(newItemPosition).getTimeStamp();
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Person oldPerson = oldPersons.get(oldItemPosition);
            Person newPerson = newPersons.get(newItemPosition);
            return oldPerson.getTimeStamp() == newPerson.getTimeStamp()
                    && oldPerson.getDate() == newPerson.getDate()
                    && oldPerson.isYearUnknown() == newPerson.isYearUnknown()
                    && Objects.equals(oldPerson.getName(), newPerson.getName());
        }
    }

    static class PersonViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvDate;
        final TextView tvAge;
        final GradientDrawable ageCircle;
        Person boundPerson;

        PersonViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.textview_calendar_person_name);
            tvDate = itemView.findViewById(R.id.textview_calendar_person_date);
            tvAge = itemView.findViewById(R.id.textview_calendar_person_age);
            Drawable background = tvAge.getBackground();
            if (background != null) {
                background.mutate();
            }
            ageCircle = background instanceof GradientDrawable circle ? circle : null;
        }
    }
}
