package ru.practicum.moviehub.http;

import com.google.gson.*;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {

    public static final int HTTP_OK = 200;
    public static final int HTTP_CREATED = 201;
    public static final int HTTP_BAD_REQUEST = 400;
    public static final int HTTP_NOT_FOUND = 404;
    public static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;
    public static final int HTTP_UNPROCESSABLE_ENTITY = 422;
    public static final int MIN_YEAR = 1888;
    public static final int MAX_TITLE_LENGTH = 100;
    public static final int ID_INDEX = 2;
    public static final int YEAR_QUERY_BEGIN = 5;
    public static final int METHOD_NOT_ALLOWED = 405;

    private final MoviesStore moviesStore;
    private final Gson gson = new Gson();

    public MoviesHandler(MoviesStore moviesStore) {
        this.moviesStore = moviesStore;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String[] pathSplit = path.split("/");
        String query = ex.getRequestURI().getQuery();

        if (method.equalsIgnoreCase("GET")) {
            if (query != null && query.startsWith("year")) {
                handleGetByYear(ex, query);
            } else if (pathSplit.length > ID_INDEX) {
                handleGetById(ex, pathSplit);
            } else {
                getAllMovie(ex);
            }

        } else if (method.equalsIgnoreCase("POST")) {
            handlePost(ex);

        } else if (method.equalsIgnoreCase("DELETE")) {
            handleDelete(ex, pathSplit);

        } else {
            sendJson(ex, METHOD_NOT_ALLOWED, gson.toJson(new ErrorResponse("Неподдерживаемый HTTP-метод")));
        }
    }

    private void handleGetByYear(HttpExchange ex, String query) throws IOException {
        String yearStr = query.substring(YEAR_QUERY_BEGIN);
        try {
            int year = Integer.parseInt(yearStr);
            List<Movie> movies = moviesStore.getMovieMap().values().stream()
                    .filter(movie -> movie.getYear() == year)
                    .toList();
            sendJson(ex, HTTP_OK, gson.toJson(movies));
        } catch (NumberFormatException e) {
            sendJson(ex, HTTP_BAD_REQUEST, gson.toJson(new ErrorResponse("Некорректный параметр запроса — 'year'")));
        }
    }

    private void handleGetById(HttpExchange ex, String[] pathSplit) throws IOException {
        Optional<Integer> idOpt = parseId(pathSplit);
        if (idOpt.isEmpty()) {
            sendJson(ex, HTTP_BAD_REQUEST, gson.toJson(new ErrorResponse("Некорректный ID")));
            return;
        }

        int id = idOpt.get();
        Movie movie = moviesStore.getMovieById(id);
        if (movie != null) {
            sendJson(ex, HTTP_OK, gson.toJson(movie));
        } else {
            sendJson(ex, HTTP_NOT_FOUND, gson.toJson(new ErrorResponse("Фильм не найден")));
        }
    }

    private void getAllMovie(HttpExchange ex) throws IOException {
        List<Movie> movies = new ArrayList<>(moviesStore.getMovieMap().values());
        sendJson(ex, HTTP_OK, gson.toJson(movies));
    }

    private Optional<Integer> parseId(String[] pathSplit) {
        String idStr = pathSplit[ID_INDEX];
        try {
            return Optional.of(Integer.parseInt(idStr));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private void handlePost(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");
        if (!contentType.equals("application/json; charset=UTF-8")) {
            sendJson(ex, HTTP_UNSUPPORTED_MEDIA_TYPE, gson.toJson(new ErrorResponse("Unsupported Media Type")));
            return;
        }
        try {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            CreateMovieRequest movieRequest = gson.fromJson(body, CreateMovieRequest.class);

            ErrorResponse validateError = validateMovie(movieRequest);

            if (validateError != null) {
                sendJson(ex, HTTP_UNPROCESSABLE_ENTITY, gson.toJson(validateError));
            } else {
                Movie newMovie = moviesStore.addMovie(movieRequest.getTitle(), movieRequest.getYear());
                sendJson(ex, HTTP_CREATED, gson.toJson(newMovie));
            }
        } catch (JsonSyntaxException e) {
            sendJson(ex, HTTP_BAD_REQUEST, gson.toJson(new ErrorResponse("Неверный JSON")));
        }
    }

    private void handleDelete(HttpExchange ex, String[] pathSplit) throws IOException {
        Optional<Integer> idOpt = parseId(pathSplit);
        if (idOpt.isEmpty()) {
            sendJson(ex, HTTP_BAD_REQUEST, gson.toJson(new ErrorResponse("Некорректный ID")));
            return;
        }

        int id = idOpt.get();
        if (moviesStore.getMovieById(id) != null) {
            moviesStore.deleteMovie(id);
            sendNoContent(ex);
        } else {
            sendJson(ex, HTTP_NOT_FOUND, gson.toJson(new ErrorResponse("Фильм не найден")));
        }
    }

    private ErrorResponse validateMovie(CreateMovieRequest movieRequest) {
        List<String> errorDetails = new ArrayList<>();

        if (movieRequest.getTitle() == null || movieRequest.getTitle().trim().isEmpty()) {
            errorDetails.add("Название фильма не должно быть пустым");
        } else if (movieRequest.getTitle().length() > MAX_TITLE_LENGTH) {
            errorDetails.add("Название фильма не должно быть длиннее 100 символов");
        }

        int nowYear = Year.now().getValue();
        if (movieRequest.getYear() < MIN_YEAR || movieRequest.getYear() > nowYear + 1) {
            errorDetails.add("Год должен быть между 1888 и " + (nowYear + 1));
        }

        return errorDetails.isEmpty() ? null : new ErrorResponse("Ошибка валидации", errorDetails);
    }
}