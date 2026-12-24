package com.dbu.attendance_managment;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DepartmentHeadReportChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Map<String, Object>> courses = new ArrayList<>();

    public DepartmentHeadReportChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setCourses(List<Map<String, Object>> values) {
        courses.clear();
        if (values != null) courses.addAll(values.subList(0, Math.min(values.size(), 6)));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        paint.setColor(0xff263238);
        paint.setTextSize(14 * density);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawText("Course attendance", 0, 20 * density, paint);
        if (courses.isEmpty()) {
            paint.setColor(0xff666666);
            canvas.drawText("No attendance data for these filters.", 0, 48 * density, paint);
            return;
        }
        float top = 38 * density;
        float labelWidth = Math.min(getWidth() * 0.34f, 130 * density);
        float barLeft = labelWidth;
        float barRight = getWidth() - 42 * density;
        for (Map<String, Object> course : courses) {
            Object code = course.get("course_code");
            Object rawValue = course.get("attendance_percentage");
            float value = rawValue instanceof Number
                    ? Math.max(0, Math.min(100, ((Number) rawValue).floatValue())) : 0;
            paint.setColor(0xff263238);
            paint.setTextSize(12 * density);
            canvas.drawText(code == null ? "Course" : String.valueOf(code),
                    0, top + 14 * density, paint);
            paint.setColor(0xffdce3e8);
            canvas.drawRect(barLeft, top, barRight, top + 17 * density, paint);
            paint.setColor(0xff1565c0);
            canvas.drawRect(barLeft, top, barLeft + (barRight - barLeft) * value / 100f,
                    top + 17 * density, paint);
            paint.setColor(0xff263238);
            canvas.drawText(rawValue == null ? "N/A" : Math.round(value) + "%",
                    barRight + 5 * density, top + 14 * density, paint);
            top += 30 * density;
        }
    }
}
