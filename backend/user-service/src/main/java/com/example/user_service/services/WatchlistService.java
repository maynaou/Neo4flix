package com.example.user_service.services;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.user_service.dto.PageResponse;
import com.example.user_service.dto.WatchlistMovieResponse;
import com.example.user_service.exception.MovieNotFoundException;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.WatchlistRepository;

@Service
public class WatchlistService {

    private final AuthRepository authRepository;
    private final WatchlistRepository watchlistRepository;

    public WatchlistService(AuthRepository authRepository, WatchlistRepository watchlistRepository) {
        this.authRepository = authRepository;
        this.watchlistRepository = watchlistRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<WatchlistMovieResponse> getMovies(String userId, int page, int size) {
        ensureUserExists(userId);
        long totalElements = watchlistRepository.countMovies(userId);
        long skip = (long) page * size;
        List<WatchlistMovieResponse> movies = watchlistRepository.findMovies(userId, skip, size);
        return PageResponse.from(movies, page, size, totalElements);
    }

    @Transactional(readOnly = true)
    public List<String> getMovieIds(String userId) {
        ensureUserExists(userId);
        return watchlistRepository.findMovieIds(userId);
    }

    @Transactional
    public void addMovie(String userId, String movieId) {
        ensureUserExists(userId);
        if (!watchlistRepository.addMovie(userId, movieId)) {
            throw new MovieNotFoundException("Film introuvable");
        }
    }

    @Transactional
    public void removeMovie(String userId, String movieId) {
        ensureUserExists(userId);
        watchlistRepository.removeMovie(userId, movieId);
    }

    private void ensureUserExists(String userId) {
        if (!authRepository.existsById(userId)) {
            throw new UserNotFoundException("Utilisateur introuvable");
        }
    }
}
