package com.example.user_service.services;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.user_service.dto.PageResponse;
import com.example.user_service.dto.WatchListResponse;
import com.example.user_service.exception.MovieNotFoundException;
import com.example.user_service.repository.WatchListRepository;

@Service
public class WatchListService {

    private final WatchListRepository watchListRepository;

    public WatchListService(WatchListRepository watchListRepository) {
        this.watchListRepository = watchListRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<WatchListResponse> getMovies(String userId, int page, int size) {
        long totalElements = watchListRepository.countMovies(userId);
        long skip = (long) page * size;
        List<WatchListResponse> movies = watchListRepository.findMovies(userId, skip, size);
        return PageResponse.from(movies, page, size, totalElements);
    }

    @Transactional(readOnly = true)
    public List<String> getMovieIds(String userId) {
        return watchListRepository.findMovieIds(userId);
    }

    @Transactional
    public void addMovie(String userId, String movieId) {
        watchListRepository.addMovie(userId, movieId).orElseThrow(() -> new MovieNotFoundException("Film introuvable"));
    }

    @Transactional
    public void removeMovie(String userId, String movieId) {
        watchListRepository.removeMovie(userId, movieId);
    }
}
