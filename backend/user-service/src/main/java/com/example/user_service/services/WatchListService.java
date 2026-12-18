package com.example.user_service.services;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.user_service.dto.PageResponse;
import com.example.user_service.dto.WatchListResponse;
import com.example.user_service.exception.MovieNotFoundException;
import com.example.user_service.repository.WatchListRepository;

@Service
public class WatchListService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final WatchListRepository watchListRepository;

    public WatchListService(WatchListRepository watchListRepository) {
        this.watchListRepository = watchListRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<WatchListResponse> getMovies(String userId, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE));
        return PageResponse.from(watchListRepository.findMovies(userId, pageable));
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
