package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {

    private static final String BASE = "http://localhost:8080";
    public static final int HTTP_OK = 200;
    public static final int HTTP_CREATED = 201;
    public static final int HTTP_NO_CONTENT = 204;
    public static final int HTTP_NOT_FOUND = 404;
    public static final int HTTP_BAD_REQUEST = 400;
    public static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;
    public static final int HTTP_UNPROCESSABLE_ENTITY = 422;
    public static final String MOVIES_PATH = "/movies";
    public static final int METHOD_NOT_ALLOWED = 405;

    private static MoviesServer server;
    private static HttpClient client;
    private static MoviesStore moviesStore;
    private final Gson gson = new Gson();

    @BeforeAll
    static void beforeAll() {
        moviesStore = new MoviesStore();
        server = new MoviesServer(moviesStore, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @BeforeEach
    void beforeEach() {
        moviesStore.clearMovieMap();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) {
            server.stop();
        }
    }

    private HttpResponse<String> sendGet(String path) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .GET()
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendPost(String jsonBody) throws IOException, InterruptedException {
        HttpRequest reqPost = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MoviesApiTest.MOVIES_PATH))
                .headers("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        return client.send(reqPost, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendDelete(String path) throws IOException, InterruptedException {
        HttpRequest reqDel = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .DELETE()
                .build();

        return client.send(reqDel, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String jsonMovie(String title, int year) {
        return "{\"title\":\"" + title + "\",\"year\":" + year + "}";
    }

    private void assertContentType(HttpResponse<?> response) {
        String contentTypeHeaderValue =
                response.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> respGet = sendGet(MOVIES_PATH);

        assertEquals(HTTP_OK, respGet.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet);

        String body = respGet.body().trim();
        List<Movie> movieList = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertTrue(movieList.isEmpty());
    }

    @Test
    void getMovies_returnCorrectArrayMovies() throws Exception {
        HttpResponse<String> respPost1 = sendPost(jsonMovie("Довод", 2020));
        HttpResponse<String> respPost2 = sendPost(jsonMovie("Игры разума", 2001));
        HttpResponse<String> respPost3 = sendPost(jsonMovie("Чужой", 1979));

        HttpResponse<String> respGet = sendGet(MOVIES_PATH);

        assertEquals(HTTP_OK, respGet.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet);

        String body = respGet.body().trim();
        List<Movie> movieList = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertFalse(movieList.isEmpty());

        Set<String> expectedTitles = Set.of("Довод", "Игры разума", "Чужой");
        Set<String> actualTitles = movieList.stream()
                .map(Movie::getTitle)
                .collect(Collectors.toSet());
        assertEquals(expectedTitles, actualTitles);
    }

    @Test
    void postMovies_returnOurFilm() throws Exception {
        HttpResponse<String> respPost = sendPost(jsonMovie("Довод", 2020));

        assertEquals(HTTP_CREATED, respPost.statusCode(), "POST /movies должен вернуть 201");
        assertContentType(respPost);

        String body = respPost.body().trim();
        Movie movie = gson.fromJson(body, Movie.class);
        assertEquals("Довод", movie.getTitle());
        assertEquals(2020, movie.getYear());
        assertTrue(movie.getId() > 0);
    }

    @Test
    void postMovies_returnError_WithEmptyTitle() throws Exception {
        HttpResponse<String> respPost = sendPost(jsonMovie("   ", 2020));

        assertEquals(HTTP_UNPROCESSABLE_ENTITY, respPost.statusCode(), "POST /movies должен вернуть 422");

        String body = respPost.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().contains("Название фильма не должно быть пустым"));
    }

    @Test
    void postMovies_returnError_WithTooLongTitle() throws Exception {
        String longTitle = "a".repeat(101);
        HttpResponse<String> respPost = sendPost(jsonMovie(longTitle, 2020));

        assertEquals(HTTP_UNPROCESSABLE_ENTITY, respPost.statusCode(), "POST /movies должен вернуть 422");

        String body = respPost.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().contains("Название фильма не должно быть длиннее 100 символов"));
    }

    @Test
    void postMovies_returnError_WithUncorrectedYear() throws Exception {
        HttpResponse<String> respPost = sendPost(jsonMovie("Довод", 2028));

        assertEquals(HTTP_UNPROCESSABLE_ENTITY, respPost.statusCode(), "POST /movies должен вернуть 422");

        String body = respPost.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        int nowYear = Year.now().getValue();
        assertTrue(error.getDetails().contains("Год должен быть между 1888 и " + (nowYear + 1)));
    }

    @Test
    void postMovies_returnError_WithUncorrectedJSON() throws Exception {
        String jsonBody = "{\"Некорректный Json\"}";
        HttpResponse<String> respPost = sendPost(jsonBody);

        assertEquals(HTTP_BAD_REQUEST, respPost.statusCode(), "POST /movies должен вернуть 400");

        String body = respPost.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Неверный JSON", error.getError());
    }

    @Test
    void postMovies_returnError_WithUncorrectedContentType() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(jsonMovie("Довод", 2028), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> respPost =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(HTTP_UNSUPPORTED_MEDIA_TYPE, respPost.statusCode(), "POST /movies должен вернуть 415");
    }

    @Test
    void getMoviesById_returnOurFilm() throws Exception {
        HttpResponse<String> respPost1 = sendPost(jsonMovie("Довод", 2020));
        HttpResponse<String> respPost2 = sendPost(jsonMovie("Игры разума", 2001));
        HttpResponse<String> respPost3 = sendPost(jsonMovie("Чужой", 1979));

        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "/2");

        assertEquals(HTTP_OK, respGet.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet);

        String body = respGet.body().trim();
        Movie movie = gson.fromJson(body, Movie.class);
        assertEquals("Игры разума", movie.getTitle());
        assertEquals(2001, movie.getYear());
        assertEquals(2, movie.getId());
    }

    @Test
    void getMoviesById_returnError() throws Exception {
        HttpResponse<String> respPost = sendPost(jsonMovie("Довод", 2020));

        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "/3");

        assertEquals(HTTP_NOT_FOUND, respGet.statusCode(), "GET /movies должен вернуть 404");

        String body = respGet.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Фильм не найден", error.getError());
    }

    @Test
    void getMoviesByUncorrectedId_returnError() throws Exception {
        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "/abc");

        assertEquals(HTTP_BAD_REQUEST, respGet.statusCode(), "GET /movies должен вернуть 400");

        String body = respGet.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Некорректный ID", error.getError());
    }

    @Test
    void deleteMoviesByCorrectlyId() throws Exception {
        HttpResponse<String> respPost1 = sendPost(jsonMovie("Довод", 2020));
        HttpResponse<String> respPost2 = sendPost(jsonMovie("Игры разума", 2001));

        HttpResponse<String> respDel = sendDelete(MOVIES_PATH + "/1");
        assertEquals(HTTP_NO_CONTENT, respDel.statusCode(), "DELETE /movies должен вернуть 204");
        assertContentType(respDel);

        HttpResponse<String> respGet1 = sendGet(MOVIES_PATH + "/1");
        assertEquals(HTTP_NOT_FOUND, respGet1.statusCode(), "GET /movies должен вернуть 404");

        HttpResponse<String> respGet2 = sendGet(MOVIES_PATH + "/2");
        assertEquals(HTTP_OK, respGet2.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet2);
    }

    @Test
    void deleteMoviesById_returnError() throws Exception {
        HttpResponse<String> respPost = sendPost(jsonMovie("Довод", 2020));

        HttpResponse<String> respDel = sendDelete(MOVIES_PATH + "/2");
        assertEquals(HTTP_NOT_FOUND, respDel.statusCode(), "DELETE /movies должен вернуть 404");

        String body = respDel.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Фильм не найден", error.getError());
    }

    @Test
    void deleteMoviesByUncorrectedId_returnError() throws Exception {
        HttpResponse<String> respDel = sendDelete(MOVIES_PATH + "/abc");
        assertEquals(HTTP_BAD_REQUEST, respDel.statusCode(), "DELETE /movies должен вернуть 400");

        String body = respDel.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Некорректный ID", error.getError());
    }

    @Test
    void getMoviesByCorrectlyYear_returnListMovie() throws Exception {
        HttpResponse<String> respPost1 = sendPost(jsonMovie("Довод", 2020));
        HttpResponse<String> respPost2 = sendPost(jsonMovie("Игры разума", 2001));
        HttpResponse<String> respPost3 = sendPost(jsonMovie("Чужой", 1979));
        HttpResponse<String> respPost4 = sendPost(jsonMovie("Гренландия", 2020));

        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "?year=2020");
        assertEquals(HTTP_OK, respGet.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet);

        String body = respGet.body().trim();
        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertEquals(2, movies.size());
        assertTrue(movies.stream().allMatch(movie -> movie.getYear() == 2020));
    }

    @Test
    void getMoviesByCorrectlyYear_returnEmptyList() throws Exception {
        HttpResponse<String> respPost2 = sendPost(jsonMovie("Игры разума", 2001));
        HttpResponse<String> respPost3 = sendPost(jsonMovie("Чужой", 1979));

        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "?year=2020");

        assertEquals(HTTP_OK, respGet.statusCode(), "GET /movies должен вернуть 200");
        assertContentType(respGet);

        String body = respGet.body().trim();
        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());
        assertTrue(movies.isEmpty());
    }

    @Test
    void getMoviesByUncorrectedYear_returnError() throws Exception {
        HttpResponse<String> respGet = sendGet(MOVIES_PATH + "?year=abc");

        assertEquals(HTTP_BAD_REQUEST, respGet.statusCode(), "GET /movies должен вернуть 400");

        String body = respGet.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Некорректный параметр запроса — 'year'", error.getError());
    }

    @Test
    void unsupportedHttpMethod_returnError() throws Exception {
        HttpRequest reqPut = HttpRequest.newBuilder()
                .uri(URI.create(BASE + MOVIES_PATH))
                .headers("Content-Type", "application/json; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(jsonMovie("Довод", 2020), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> respPut = client.send(reqPut, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(METHOD_NOT_ALLOWED, respPut.statusCode(), "Put /movies должен вернуть 405");

        String body = respPut.body().trim();
        ErrorResponse error = gson.fromJson(body, ErrorResponse.class);
        assertEquals("Неподдерживаемый HTTP-метод", error.getError());
    }
}