package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.HashMap;
import java.util.Map;

public class MoviesStore {

    private final Map<Integer, Movie> movieMap;
    private int nextId = 1;

    public MoviesStore() {
        movieMap = new HashMap<>();
    }

    public Map<Integer, Movie> getMovieMap() {
        return movieMap;
    }

    public Movie getMovieById(int id) {
        return movieMap.get(id);
    }

    public Movie addMovie(String title, int year) {
        Movie movie = new Movie(title, year, nextId++);
        movieMap.put(movie.getId(), movie);
        return movie;
    }

    public void deleteMovie(int id) {
        movieMap.remove(id);
    }

    public void clearMovieMap() {
        movieMap.clear();
        nextId = 1;
    }
}