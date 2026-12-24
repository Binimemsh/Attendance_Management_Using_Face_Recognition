package com.dbu.attendance_managment.api;

import android.content.Context;
import android.content.SharedPreferences;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

public class RetrofitClient {
    public static final String DEFAULT_BASE_URL = "http://10.0.2.2:8000/";
    private static final String PREF_NAME = "server_config";
    private static final String KEY_BASE_URL = "base_url";

    private static String currentBaseUrl = null;
    private static Retrofit retrofit = null;

    public static String getBaseUrl(Context context) {
        if (currentBaseUrl == null) {
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            currentBaseUrl = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL);
        }
        return currentBaseUrl;
    }

    public static void setBaseUrl(Context context, String newBaseUrl) {
        if (newBaseUrl == null || newBaseUrl.trim().isEmpty()) {
            newBaseUrl = DEFAULT_BASE_URL;
        }
        newBaseUrl = newBaseUrl.trim();
        if (!newBaseUrl.startsWith("http://") && !newBaseUrl.startsWith("https://")) {
            newBaseUrl = "http://" + newBaseUrl;
        }
        if (!newBaseUrl.endsWith("/")) {
            newBaseUrl = newBaseUrl + "/";
        }

        currentBaseUrl = newBaseUrl;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_BASE_URL, currentBaseUrl).apply();
        retrofit = null;
    }

    public static ApiService getApiService() {
        if (currentBaseUrl == null) {
            currentBaseUrl = DEFAULT_BASE_URL;
        }
        return getApiService(currentBaseUrl);
    }

    public static ApiService getApiService(Context context) {
        String url = getBaseUrl(context);
        return getApiService(url);
    }

    private static synchronized ApiService getApiService(String url) {
        if (retrofit == null || !url.equals(currentBaseUrl)) {
            currentBaseUrl = url;
            HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.NONE);

            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .writeTimeout(15, TimeUnit.SECONDS)
                    .addInterceptor(loggingInterceptor)
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(currentBaseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(ApiService.class);
    }
}
