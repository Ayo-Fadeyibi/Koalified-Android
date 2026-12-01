package com.koalified.Fragments;

import android.app.AlertDialog;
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

import com.koalified.Components.Importing.ImporterICS;
import com.koalified.R;
import com.koalified.databinding.FragmentTodayBinding;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TodayFragment extends Fragment {
    private final ExecutorService importExecutor =
            Executors.newSingleThreadExecutor();
    private boolean importedTimetable = false;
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

        importExecutor.execute(() -> {
            try {
                List<?> events = ImporterICS.importFromUri(
                        requireContext().getContentResolver(),
                        uri
                );
                showImportResult(events.size() + " calendar events imported", true);

            } catch (IOException | RuntimeException exception) {
                showImportResult("Import failed: " + exception.getMessage(), false);
            }
        });
    }

    private void showImportResult(String message, boolean importSucceeded) {
        if (!isAdded()) {
            return;
        }
        requireActivity().runOnUiThread(() ->
                {
                    if (importSucceeded) {
                        importedTimetable = true;
                        if (binding != null) {
                            binding.setImportedTimetable(true);
                        }
                    }
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        this.importedTimetable = ImporterICS.getImportedEvents().isEmpty();
        binding = FragmentTodayBinding.inflate(inflater, container, false);
        binding.setImportedTimetable(importedTimetable);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);

        View importTimetable = view.findViewById(R.id.action_today_import_timetable);
        View addClass = view.findViewById(R.id.action_today_add_class);

        importTimetable.setOnClickListener(v -> showImportOptions());

        addClass.setOnClickListener(v -> openFragment(new TimetableFragment()));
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
        if (getParentFragmentManager() != null) {
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.home_container, fragment)
                    .addToBackStack(null)
                    .commit();
        }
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
        importExecutor.execute(() -> {
            try {
                List<?> events = ImporterICS.importFromUrl(url);
                showImportResult(events.size() + " calendar events imported", true);
            } catch (IOException | RuntimeException exception) {
                showImportResult("Import failed: " + exception.getMessage(), false);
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