package com.dbu.attendance_managment.api;

import com.dbu.attendance_managment.models.AuthModels;
import com.dbu.attendance_managment.models.Course;
import com.dbu.attendance_managment.models.User;
import com.dbu.attendance_managment.models.AdminModels;
import com.dbu.attendance_managment.models.AcademicModels;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.PATCH;
import retrofit2.http.DELETE;
import java.util.Map;
import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.http.Multipart;
import retrofit2.http.Part;

public interface ApiService {
    @GET("api/v1/student/profile/")
    Call<Map<String, Object>> getStudentProfile(@Header("Authorization") String token);

    @GET("api/v1/student/courses/")
    Call<List<Map<String, Object>>> getStudentCourses(@Header("Authorization") String token);

    @GET("api/v1/student/schedule/")
    Call<List<Map<String, Object>>> getStudentSchedule(@Header("Authorization") String token);

    @GET("api/v1/student/attendance/")
    Call<List<Map<String, Object>>> getStudentAttendance(@Header("Authorization") String token);

    @GET("api/v1/student/attendance/summary/")
    Call<Map<String, Object>> getStudentAttendanceSummary(@Header("Authorization") String token);

    @GET("api/v1/student/planner/")
    Call<List<Map<String, Object>>> getStudentPlanner(@Header("Authorization") String token);

    @GET("api/v1/student/calendar/")
    Call<List<Map<String, Object>>> getStudentCalendar(@Header("Authorization") String token);

    @GET("api/v1/student/notifications/")
    Call<List<Map<String, Object>>> getStudentNotifications(@Header("Authorization") String token);

    @POST("api/v1/student/notifications/read-all/")
    Call<Map<String, Object>> markAllStudentNotificationsRead(@Header("Authorization") String token);

    @POST("api/v1/student/notifications/{notification_id}/read/")
    Call<Map<String, Object>> markStudentNotificationRead(@Header("Authorization") String token,
                                                          @Path("notification_id") int notificationId);

    @POST("api/v1/student/planner/")
    Call<Map<String, Object>> createStudentPlannerTask(@Header("Authorization") String token,
                                                       @Body Map<String, Object> body);

    @PATCH("api/v1/student/planner/{task_id}/")
    Call<Map<String, Object>> updateStudentPlannerTask(@Header("Authorization") String token,
                                                       @Path("task_id") int taskId,
                                                       @Body Map<String, Object> body);

    @DELETE("api/v1/student/planner/{task_id}/")
    Call<Void> deleteStudentPlannerTask(@Header("Authorization") String token,
                                        @Path("task_id") int taskId);

    @POST("api/v1/recognition/enrollment/start/")
    Call<Map<String, Object>> startFaceEnrollment(@Header("Authorization") String token, @Body Map<String, Object> body);

    @GET("api/v1/recognition/enrollment/status/")
    Call<Map<String, Object>> getFaceEnrollmentStatus(@Header("Authorization") String token);

    @Multipart
    @POST("api/v1/recognition/enrollment/images/")
    Call<Map<String, Object>> uploadFaceEnrollmentImage(@Header("Authorization") String token,
                                                        @Part MultipartBody.Part image,
                                                        @retrofit2.http.Part("sequence") okhttp3.RequestBody sequence,
                                                        @retrofit2.http.Part("angle") okhttp3.RequestBody angle);

    @POST("api/v1/recognition/enrollment/submit/")
    Call<Map<String, Object>> submitFaceEnrollment(@Header("Authorization") String token);

    @DELETE("api/v1/recognition/enrollment/my-face/")
    Call<Map<String, Object>> withdrawFaceEnrollment(@Header("Authorization") String token);

    @GET("api/v1/recognition/enrollment/pending/")
    Call<List<Map<String, Object>>> getPendingFaceEnrollments(@Header("Authorization") String token,
                                                               @Query("status") String status);

    @POST("api/v1/recognition/enrollment/{enrollment_id}/review/")
    Call<Map<String, Object>> reviewFaceEnrollment(@Header("Authorization") String token,
                                                    @Path("enrollment_id") int enrollmentId,
                                                    @Body Map<String, Object> body);
    @GET("api/v1/student/dashboard/")
    Call<AcademicModels.StudentDashboard> getStudentDashboard(@Header("Authorization") String token);

    @POST("api/v1/auth/login/")
    Call<AuthModels.LoginResponse> login(@Body AuthModels.LoginRequest loginRequest);

    @POST("api/v1/auth/refresh/")
    Call<AuthModels.RefreshResponse> refreshToken(@Body AuthModels.RefreshRequest request);

    @POST("api/v1/auth/logout/")
    Call<AuthModels.ApiResponse> logout(@Header("Authorization") String token, @Body AuthModels.LogoutRequest request);

    @POST("api/v1/auth/change-password/")
    Call<AuthModels.ApiResponse> changePassword(@Header("Authorization") String token, @Body AuthModels.ChangePasswordRequest request);

    @POST("api/v1/auth/first-login/change-password/")
    Call<AuthModels.LoginResponse> changeFirstLoginPassword(@Header("Authorization") String token, @Body AuthModels.ChangePasswordRequest request);

    @POST("api/v1/auth/password-reset/request/")
    Call<AuthModels.PasswordResetResponse> requestPasswordReset(@Body AuthModels.PasswordResetRequest request);

    @POST("api/v1/auth/password-reset/confirm/")
    Call<AuthModels.ApiResponse> confirmPasswordReset(@Body AuthModels.PasswordResetConfirmRequest request);

    @GET("api/v1/auth/me/")
    Call<User> getUserProfile(@Header("Authorization") String token);

    @GET("api/v1/auth/biometric-policy/")
    Call<AuthModels.BiometricPolicyResponse> getBiometricPolicy(@Header("Authorization") String token);

    @GET("api/v1/lecturer/courses/")
    Call<List<Course>> getLecturerCourses(@Header("Authorization") String token);

    @GET("api/v1/lecturer/dashboard/")
    Call<Map<String, Object>> getLecturerDashboard(@Header("Authorization") String token);

    @GET("api/v1/department-head/dashboard/")
    Call<Map<String, Object>> getDepartmentHeadDashboard(@Header("Authorization") String token);

    @GET("api/v1/department-head/options/")
    Call<Map<String, Object>> getDepartmentHeadOptions(@Header("Authorization") String token);

    @GET("api/v1/department-head/students/")
    Call<List<Map<String, Object>>> getDepartmentHeadStudents(@Header("Authorization") String token);

    @GET("api/v1/department-head/lecturers/")
    Call<List<Map<String, Object>>> getDepartmentHeadLecturers(@Header("Authorization") String token);

    @GET("api/v1/department-head/courses/")
    Call<List<Map<String, Object>>> getDepartmentHeadCourses(@Header("Authorization") String token);

    @GET("api/v1/department-head/attendance/")
    Call<List<Map<String, Object>>> getDepartmentHeadAttendance(@Header("Authorization") String token);

    @GET("api/v1/department-head/attendance/")
    Call<Map<String, Object>> getDepartmentHeadAttendancePage(@Header("Authorization") String token,
                                                               @Query("page") int page,
                                                               @Query("page_size") int pageSize,
                                                               @Query("course") String course,
                                                               @Query("lecturer") String lecturer,
                                                               @Query("date") String date,
                                                               @Query("program") String program);

    @GET("api/v1/department-head/attendance/sessions/")
    Call<Map<String, Object>> getDepartmentHeadAttendanceSessions(
            @Header("Authorization") String token,
            @Query("page") int page,
            @Query("page_size") int pageSize,
            @Query("course") String course,
            @Query("lecturer") String lecturer,
            @Query("start") String start,
            @Query("end") String end,
            @Query("program") String program,
            @Query("status") String status);

    @GET("api/v1/department-head/programs/")
    Call<Map<String, Object>> getDepartmentHeadProgramsPage(@Header("Authorization") String token,
                                                              @Query("page") int page,
                                                              @Query("page_size") int pageSize);

    @GET("api/v1/department-head/students/")
    Call<Map<String, Object>> getDepartmentHeadStudentsPage(@Header("Authorization") String token,
                                                              @Query("page") int page,
                                                              @Query("page_size") int pageSize,
                                                              @Query("search") String search);

    @GET("api/v1/department-head/lecturers/")
    Call<Map<String, Object>> getDepartmentHeadLecturersPage(@Header("Authorization") String token,
                                                              @Query("page") int page,
                                                              @Query("page_size") int pageSize,
                                                              @Query("search") String search);

    @GET("api/v1/department-head/courses/")
    Call<Map<String, Object>> getDepartmentHeadCoursesPage(@Header("Authorization") String token,
                                                            @Query("page") int page,
                                                            @Query("page_size") int pageSize,
                                                            @Query("search") String search);

    @GET("api/v1/department-head/schedules/")
    Call<List<Map<String, Object>>> getDepartmentHeadSchedules(@Header("Authorization") String token);

    @GET("api/v1/department-head/schedules/")
    Call<Map<String, Object>> getDepartmentHeadSchedulesPage(@Header("Authorization") String token,
                                                              @Query("page") int page,
                                                              @Query("page_size") int pageSize,
                                                              @Query("search") String search);

    @GET("api/v1/department-head/activity/")
    Call<Map<String, Object>> getDepartmentHeadActivity(@Header("Authorization") String token,
                                                         @Query("page") int page,
                                                         @Query("page_size") int pageSize);

    @GET("api/v1/department-head/department/")
    Call<Map<String, Object>> getDepartmentHeadDepartment(@Header("Authorization") String token);

    @GET("api/v1/department-head/students/{id}/")
    Call<Map<String, Object>> getDepartmentHeadStudent(@Header("Authorization") String token, @Path("id") int id);

    @POST("api/v1/department-head/students/")
    Call<Map<String, Object>> createDepartmentHeadStudent(@Header("Authorization") String token, @Body Map<String, Object> body);

    @PATCH("api/v1/department-head/students/{id}/")
    Call<Map<String, Object>> patchDepartmentHeadStudent(@Header("Authorization") String token, @Path("id") int id, @Body Map<String, Object> body);

    @GET("api/v1/department-head/lecturers/{id}/")
    Call<Map<String, Object>> getDepartmentHeadLecturer(@Header("Authorization") String token, @Path("id") int id);

    @POST("api/v1/department-head/lecturers/")
    Call<Map<String, Object>> createDepartmentHeadLecturer(@Header("Authorization") String token, @Body Map<String, Object> body);

    @PATCH("api/v1/department-head/lecturers/{id}/")
    Call<Map<String, Object>> patchDepartmentHeadLecturer(@Header("Authorization") String token, @Path("id") int id, @Body Map<String, Object> body);

    @GET("api/v1/department-head/programs/{id}/")
    Call<Map<String, Object>> getDepartmentHeadProgram(@Header("Authorization") String token, @Path("id") int id);

    @POST("api/v1/department-head/programs/")
    Call<Map<String, Object>> createDepartmentHeadProgram(@Header("Authorization") String token, @Body Map<String, Object> body);

    @PATCH("api/v1/department-head/programs/{id}/")
    Call<Map<String, Object>> patchDepartmentHeadProgram(@Header("Authorization") String token, @Path("id") int id, @Body Map<String, Object> body);

    @GET("api/v1/department-head/courses/{id}/")
    Call<Map<String, Object>> getDepartmentHeadCourse(@Header("Authorization") String token, @Path("id") int id);

    @POST("api/v1/department-head/courses/")
    Call<Map<String, Object>> createDepartmentHeadCourse(@Header("Authorization") String token, @Body Map<String, Object> body);

    @PATCH("api/v1/department-head/courses/{id}/")
    Call<Map<String, Object>> patchDepartmentHeadCourse(@Header("Authorization") String token, @Path("id") int id, @Body Map<String, Object> body);

    @GET("api/v1/department-head/schedules/{id}/")
    Call<Map<String, Object>> getDepartmentHeadSchedule(@Header("Authorization") String token, @Path("id") int id);

    @POST("api/v1/department-head/schedules/")
    Call<Map<String, Object>> createDepartmentHeadSchedule(@Header("Authorization") String token, @Body Map<String, Object> body);

    @PATCH("api/v1/department-head/schedules/{id}/")
    Call<Map<String, Object>> patchDepartmentHeadSchedule(@Header("Authorization") String token, @Path("id") int id, @Body Map<String, Object> body);

    @DELETE("api/v1/department-head/schedules/{id}/")
    Call<Map<String, Object>> deleteDepartmentHeadSchedule(@Header("Authorization") String token, @Path("id") int id);

    @GET("api/v1/department-head/assignments/")
    Call<Map<String, Object>> getDepartmentHeadAssignments(@Header("Authorization") String token,
                                                            @Query("page") int page,
                                                            @Query("page_size") int pageSize,
                                                            @Query("search") String search);

    @POST("api/v1/department-head/assignments/")
    Call<Map<String, Object>> createDepartmentHeadAssignment(@Header("Authorization") String token, @Body Map<String, Object> body);

    @DELETE("api/v1/department-head/assignments/{id}/")
    Call<Map<String, Object>> deleteDepartmentHeadAssignment(@Header("Authorization") String token, @Path("id") int id);

    @GET("api/v1/department-head/enrollments/")
    Call<Map<String,Object>> getDepartmentHeadEnrollments(@Header("Authorization") String token,
                                                            @Query("page") int page,
                                                            @Query("page_size") int pageSize,
                                                            @Query("search") String search);

    @POST("api/v1/department-head/enrollments/")
    Call<Map<String,Object>> createDepartmentHeadEnrollment(@Header("Authorization") String token,
                                                             @Body Map<String, Object> body);

    @GET("api/v1/department-head/attendance/sessions/{id}/")
    Call<Map<String, Object>> getDepartmentHeadAttendanceSession(@Header("Authorization") String token, @Path("id") int id);

    @GET("api/v1/department-head/reports/")
    Call<Map<String, Object>> getDepartmentHeadReports(
            @Header("Authorization") String token,
            @Query("start") String start,
            @Query("end") String end,
            @Query("program") String program,
            @Query("course") String course,
            @Query("semester") String semester);

    @GET("api/v1/department-head/reports/")
    Call<ResponseBody> exportDepartmentHeadReportCsv(
            @Header("Authorization") String token,
            @Query("format") String format,
            @Query("start") String start,
            @Query("end") String end,
            @Query("program") String program,
            @Query("course") String course,
            @Query("semester") String semester);

    @GET("api/v1/admin/dashboard/stats/")
    Call<AdminModels.DashboardStats> getAdminDashboardStats(@Header("Authorization") String token);

    @GET("api/v1/admin/users/")
    Call<AdminModels.UserPage> getAdminUsers(
            @Header("Authorization") String token,
            @Query("search") String search,
            @Query("role") String role,
            @Query("department") String department,
            @Query("program") String program,
            @Query("is_active") String isActive,
            @Query("page") int page,
            @Query("page_size") int pageSize);

    @GET("api/v1/admin/users/{id}/")
    Call<User> getAdminUser(@Header("Authorization") String token, @Path("id") int id);

    @GET("api/v1/audit/logs/")
    Call<List<AdminModels.AuditLog>> getAuditLogs(@Header("Authorization") String token,
                                                   @Query("search") String search);

    @GET("api/v1/academics/departments/")
    Call<List<AcademicModels.Department>> getDepartments(@Header("Authorization") String token);

    @GET("api/v1/academics/departments/")
    Call<List<AcademicModels.Department>> searchAdminDepartments(
            @Header("Authorization") String token, @Query("search") String search);

    @GET("api/v1/academics/programs/")
    Call<List<AcademicModels.Program>> getPrograms(@Header("Authorization") String token,
                                                    @Query("department") String departmentId);

    @GET("api/v1/academics/courses/")
    Call<List<AcademicModels.Course>> getCourses(@Header("Authorization") String token);

    @GET("api/v1/academics/semesters/")
    Call<List<AcademicModels.Semester>> getSemesters(@Header("Authorization") String token);

    @GET("api/v1/academics/classrooms/")
    Call<List<AcademicModels.Classroom>> getClassrooms(@Header("Authorization") String token);

    @GET("api/v1/academics/schedules/")
    Call<List<AcademicModels.Schedule>> getSchedules(@Header("Authorization") String token);

    @GET("api/v1/academics/assignments/")
    Call<List<AcademicModels.LecturerAssignment>> getAssignments(
            @Header("Authorization") String token);

    @POST("api/v1/admin/users/")
    Call<Map<String, Object>> provisionAdminUser(@Header("Authorization") String token,
                                                  @Body Map<String, Object> body);

    @PATCH("api/v1/admin/users/{id}/")
    Call<User> patchAdminUser(@Header("Authorization") String token, @Path("id") int id,
                              @Body Map<String, Object> body);

    @POST("api/v1/admin/users/{id}/activate/")
    Call<Map<String, Object>> activateAdminUser(@Header("Authorization") String token,
                                                 @Path("id") int id);

    @POST("api/v1/admin/users/{id}/deactivate/")
    Call<Map<String, Object>> deactivateAdminUser(@Header("Authorization") String token,
                                                   @Path("id") int id);

    @POST("api/v1/admin/users/{id}/revoke-sessions/")
    Call<Map<String, Object>> revokeAdminUserSessions(@Header("Authorization") String token,
                                                       @Path("id") int id);

    @POST("api/v1/admin/users/{id}/reset-password/")
    Call<Map<String, Object>> resetAdminUserPassword(@Header("Authorization") String token,
                                                      @Path("id") int id);

    @POST("api/v1/academics/departments/")
    Call<Map<String, Object>> createDepartment(@Header("Authorization") String token,
                                                @Body Map<String, Object> body);

    @PATCH("api/v1/academics/departments/{id}/")
    Call<Map<String, Object>> patchDepartment(@Header("Authorization") String token,
                                              @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/programs/")
    Call<Map<String, Object>> createProgram(@Header("Authorization") String token,
                                            @Body Map<String, Object> body);

    @PATCH("api/v1/academics/programs/{id}/")
    Call<Map<String, Object>> patchProgram(@Header("Authorization") String token,
                                           @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/semesters/")
    Call<Map<String, Object>> createSemester(@Header("Authorization") String token,
                                             @Body Map<String, Object> body);

    @PATCH("api/v1/academics/semesters/{id}/")
    Call<Map<String, Object>> patchSemester(@Header("Authorization") String token,
                                            @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/courses/")
    Call<Map<String, Object>> createCourse(@Header("Authorization") String token,
                                           @Body Map<String, Object> body);

    @PATCH("api/v1/academics/courses/{id}/")
    Call<Map<String, Object>> patchCourse(@Header("Authorization") String token,
                                          @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/classrooms/")
    Call<Map<String, Object>> createClassroom(@Header("Authorization") String token,
                                              @Body Map<String, Object> body);

    @PATCH("api/v1/academics/classrooms/{id}/")
    Call<Map<String, Object>> patchClassroom(@Header("Authorization") String token,
                                             @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/schedules/")
    Call<Map<String, Object>> createSchedule(@Header("Authorization") String token,
                                             @Body Map<String, Object> body);

    @PATCH("api/v1/academics/schedules/{id}/")
    Call<Map<String, Object>> patchSchedule(@Header("Authorization") String token,
                                            @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/enrollments/")
    Call<Map<String, Object>> createEnrollment(@Header("Authorization") String token,
                                               @Body Map<String, Object> body);

    @PATCH("api/v1/academics/enrollments/{id}/")
    Call<Map<String, Object>> patchEnrollment(@Header("Authorization") String token,
                                              @Path("id") int id, @Body Map<String, Object> body);

    @POST("api/v1/academics/assignments/")
    Call<Map<String, Object>> createAssignment(@Header("Authorization") String token,
                                               @Body Map<String, Object> body);

    @PATCH("api/v1/academics/assignments/{id}/")
    Call<Map<String, Object>> patchAssignment(@Header("Authorization") String token,
                                              @Path("id") int id, @Body Map<String, Object> body);

    @DELETE("api/v1/academics/{entity}/{id}/")
    Call<Void> deleteAcademic(@Header("Authorization") String token,
                              @Path("entity") String entity, @Path("id") int id);
}
