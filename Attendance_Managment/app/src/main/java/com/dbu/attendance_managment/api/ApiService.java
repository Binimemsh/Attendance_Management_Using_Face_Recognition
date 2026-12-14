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

public interface ApiService {
    @POST("api/v1/auth/login/")
    Call<AuthModels.LoginResponse> login(@Body AuthModels.LoginRequest loginRequest);

    @POST("api/v1/auth/refresh/")
    Call<AuthModels.RefreshResponse> refreshToken(@Body AuthModels.RefreshRequest request);

    @POST("api/v1/auth/logout/")
    Call<AuthModels.ApiResponse> logout(@Header("Authorization") String token, @Body AuthModels.LogoutRequest request);

    @POST("api/v1/auth/change-password/")
    Call<AuthModels.ApiResponse> changePassword(@Header("Authorization") String token, @Body AuthModels.ChangePasswordRequest request);

    @POST("api/v1/auth/password-reset/request/")
    Call<AuthModels.PasswordResetResponse> requestPasswordReset(@Body AuthModels.PasswordResetRequest request);

    @POST("api/v1/auth/password-reset/confirm/")
    Call<AuthModels.ApiResponse> confirmPasswordReset(@Body AuthModels.PasswordResetConfirmRequest request);

    @GET("api/v1/auth/me/")
    Call<User> getUserProfile(@Header("Authorization") String token);

    @GET("api/v1/auth/biometric-policy/")
    Call<AuthModels.BiometricPolicyResponse> getBiometricPolicy(@Header("Authorization") String token);

    @GET("api/v1/academics/lecturer/courses/")
    Call<List<Course>> getLecturerCourses(@Header("Authorization") String token);

    @GET("api/v1/admin/dashboard/stats/")
    Call<AdminModels.DashboardStats> getAdminDashboardStats(@Header("Authorization") String token);

    @GET("api/v1/admin/users/")
    Call<AdminModels.UserPage> getAdminUsers(
            @Header("Authorization") String token,
            @Query("search") String search,
            @Query("role") String role,
            @Query("department") String department,
            @Query("program") String program,
            @Query("is_active") String isActive);

    @GET("api/v1/audit/logs/")
    Call<List<AdminModels.AuditLog>> getAuditLogs(@Header("Authorization") String token,
                                                   @Query("search") String search);

    @GET("api/v1/academics/departments/")
    Call<List<AcademicModels.Department>> getDepartments(@Header("Authorization") String token);

    @GET("api/v1/academics/courses/")
    Call<List<AcademicModels.Course>> getCourses(@Header("Authorization") String token);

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
