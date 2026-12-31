package com.koalified.Views;

import android.app.AlertDialog;
import android.net.Uri;
import android.widget.EditText;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import java.util.function.Consumer;

/**
 * Shared file and URL import controls for calendar screens.
 */
public final class CalendarImportUi {
    private final Fragment fragment;
    private final Consumer<Uri> onFileSelected;
    private final Consumer<String> onUrlSubmitted;
    private final ActivityResultLauncher<String[]> filePicker;

    public CalendarImportUi(
            @NonNull Fragment fragment,
            @NonNull Consumer<Uri> onFileSelected,
            @NonNull Consumer<String> onUrlSubmitted
    ) {
        this.fragment = fragment;
        this.onFileSelected = onFileSelected;
        this.onUrlSubmitted = onUrlSubmitted;
        filePicker = fragment.registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        this.onFileSelected.accept(uri);
                    }
                }
        );
    }

    public void showOptions() {
        new AlertDialog.Builder(fragment.requireContext())
                .setTitle("Import timetable")
                .setItems(new String[]{"Choose .ics file", "Import from calendar URL"},
                        (dialog, which) -> {
                            if (which == 0) {
                                filePicker.launch(new String[]{
                                        "text/calendar",
                                        "application/ics",
                                        "application/octet-stream"
                                });
                            } else {
                                showUrlDialog();
                            }
                        })
                .show();
    }

    private void showUrlDialog() {
        EditText input = new EditText(fragment.requireContext());
        input.setHint("https://...");
        input.setSingleLine(true);

        new AlertDialog.Builder(fragment.requireContext())
                .setTitle("Calendar URL")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import",
                        (dialog, which) -> onUrlSubmitted.accept(input.getText().toString()))
                .show();
    }
}