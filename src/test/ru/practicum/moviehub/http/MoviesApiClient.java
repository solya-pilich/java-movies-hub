package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import ru.practicum.moviehub.model.Movie;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MoviesApiClient {

    public static final String MOVIES_PATH = "/movies";

    private static final String BASE = "http://localhost:8080";
    private static HttpClient client;
    private final Gson gson = new Gson();

    public MoviesApiClient() {
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    HttpResponse<String> sendGet(String path) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .GET()
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<String> addMovie(String jsonBody) throws IOException, InterruptedException {
        HttpRequest reqPost = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        return client.send(reqPost, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<String> addMovie(String title, int year) throws IOException, InterruptedException {
        String jsonBody = "{\"title\":\"" + title + "\",\"year\":" + year + "}";
        HttpRequest reqPost = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        return client.send(reqPost, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<String> addMovie(String title, int year, String contentType) throws IOException, InterruptedException {
        String jsonBody = "{\"title\":\"" + title + "\",\"year\":" + year + "}";
        HttpRequest reqPost = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        return client.send(reqPost, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<String> sendDelete(String path) throws IOException, InterruptedException {
        HttpRequest reqDel = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .DELETE()
                .build();

        return client.send(reqDel, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    HttpResponse<String> sendPut(String jsonBody) throws IOException, InterruptedException {
        HttpRequest reqPut = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", "application/json; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        return client.send(reqPut, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    String jsonMovie(String title, int year) {
        return "{\"title\":\"" + title + "\",\"year\":" + year + "}";
    }

    void assertContentType(HttpResponse<?> response) {
        String contentTypeHeaderValue =
                response.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");
    }

    <T> T parseResponse(HttpResponse<String> response, Class<T> type) {
        String body = response.body().trim();
        return gson.fromJson(body, type);
    }

    List<Movie> parseResponseToMovieList(HttpResponse<String> response) {
        String body = response.body().trim();
        return gson.fromJson(body, new ListOfMoviesTypeToken().getType());
    }
}
