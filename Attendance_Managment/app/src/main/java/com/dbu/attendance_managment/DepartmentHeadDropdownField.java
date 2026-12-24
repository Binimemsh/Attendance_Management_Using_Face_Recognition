package com.dbu.attendance_managment;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public final class DepartmentHeadDropdownField {
    private final TextInputLayout layout;
    private final MaterialAutoCompleteTextView input;
    private final Map<String, Map<String, Object>> optionsByLabel = new LinkedHashMap<>();
    private final Context context;
    private Map<String, Object> selectedOption;
    private String selectedLabel = "";
    private Consumer<Map<String, Object>> selectionListener;
    private Function<Map<String, Object>, String> labeler;

    private DepartmentHeadDropdownField(Context context, LinearLayout parent, String label,
                                        String helperText,
                                        List<Map<String, Object>> options,
                                        Function<Map<String, Object>, String> labeler) {
        this.context = context;
        this.labeler = labeler;
        layout = new TextInputLayout(context);
        layout.setHint(label);
        layout.setHelperText(helperText);
        layout.setEndIconMode(TextInputLayout.END_ICON_DROPDOWN_MENU);
        layout.setPadding(0, 8, 0, 8);

        input = new MaterialAutoCompleteTextView(context);
        input.setThreshold(1);
        layout.addView(input);
        parent.addView(layout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        setOptions(options, labeler);
        input.setOnClickListener(view -> input.showDropDown());
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence value, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence value, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable value) {
                if (!selectedLabel.contentEquals(value)) {
                    selectedOption = null;
                    selectedLabel = "";
                }
                layout.setError(null);
            }
        });
        input.setOnItemClickListener((adapter, view, position, itemId) -> {
            String optionLabel = String.valueOf(adapter.getItemAtPosition(position));
            selectedLabel = optionLabel;
            selectedOption = optionsByLabel.get(optionLabel);
            if (selectionListener != null && selectedOption != null) {
                selectionListener.accept(selectedOption);
            }
        });
    }

    public static DepartmentHeadDropdownField add(
            Context context, LinearLayout parent, String label, String helperText,
            List<Map<String, Object>> options,
            Function<Map<String, Object>, String> labeler) {
        return new DepartmentHeadDropdownField(
                context, parent, label, helperText, options, labeler);
    }

    public void setOnSelectionChanged(Consumer<Map<String, Object>> listener) {
        selectionListener = listener;
    }

    public void setOptions(List<Map<String, Object>> options,
                           Function<Map<String, Object>, String> optionLabeler) {
        labeler = optionLabeler;
        optionsByLabel.clear();
        List<String> labels = new ArrayList<>();
        for (Map<String, Object> option : options) {
            String optionLabel = labeler.apply(option);
            labels.add(optionLabel);
            optionsByLabel.put(optionLabel, option);
        }
        selectedOption = null;
        selectedLabel = "";
        input.setText("", false);
        input.setAdapter(new ArrayAdapter<>(
                context, android.R.layout.simple_list_item_1, labels));
        layout.setError(null);
    }

    public boolean hasSelection() {
        return selectedOption != null;
    }

    public int getSelectedId() {
        if (selectedOption == null || selectedOption.get("id") == null) return 0;
        Object value = selectedOption.get("id");
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    public Map<String, Object> getSelectedOption() {
        return selectedOption;
    }

    public void setError(String message) {
        layout.setError(message);
    }
}
