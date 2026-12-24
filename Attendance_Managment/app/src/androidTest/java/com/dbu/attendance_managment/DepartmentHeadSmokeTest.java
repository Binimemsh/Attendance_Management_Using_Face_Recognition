package com.dbu.attendance_managment;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;

@RunWith(AndroidJUnit4.class)
public class DepartmentHeadSmokeTest {
    @Test
    public void dashboardNavigatesToStudentList() {
        try (ActivityScenario<DepartmentHeadDashboardActivity> ignored =
                     ActivityScenario.launch(DepartmentHeadDashboardActivity.class)) {
            onView(withId(R.id.btnDepartmentStudents)).perform(scrollTo(), click());
            onView(withText("Students")).check(matches(isDisplayed()));
        }
    }

    @Test
    public void attendanceScreenExposesFiltersAndPagination() {
        try (ActivityScenario<DepartmentHeadAttendanceListActivity> ignored =
                     ActivityScenario.launch(DepartmentHeadAttendanceListActivity.class)) {
            onView(withId(R.id.actAttendanceProgram)).check(matches(isDisplayed()));
            onView(withId(R.id.actAttendanceCourse)).check(matches(isDisplayed()));
            onView(withId(R.id.actAttendanceLecturer)).check(matches(isDisplayed()));
            onView(withId(R.id.actAttendanceStatus)).check(matches(isDisplayed()));
            onView(withId(R.id.btnAttendanceApply)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void reportsExposeCsvAndPdfExports() {
        try (ActivityScenario<DepartmentHeadReportActivity> ignored =
                     ActivityScenario.launch(DepartmentHeadReportActivity.class)) {
            onView(withId(R.id.btnReportCsv)).check(matches(isDisplayed()));
            onView(withId(R.id.btnReportPdf)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void scheduleFormRejectsMissingSelections() {
        try (ActivityScenario<DepartmentHeadScheduleFormActivity> ignored =
                     ActivityScenario.launch(DepartmentHeadScheduleFormActivity.class)) {
            onView(withId(R.id.btnDepartmentFormSave)).perform(click());
            onView(withId(R.id.tvDepartmentFormError)).check(matches(isDisplayed()));
            onView(withText("Choose a valid course.")).check(matches(isDisplayed()));
        }
    }
}
