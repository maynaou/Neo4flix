package com.example.user_service.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.user_service.dto.PageResponse;
import com.example.user_service.dto.ProfileResponse;
import com.example.user_service.dto.UpdateProfileRequest;
import com.example.user_service.dto.WatchlistMovieResponse;
import com.example.user_service.services.ProfileService;
import com.example.user_service.services.WatchlistService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/me")
@Validated
public class MeController {

    private final ProfileService profileService;
    private final WatchlistService watchlistService;

    public MeController(ProfileService profileService, WatchlistService watchlistService) {
        this.profileService = profileService;
        this.watchlistService = watchlistService;
    }

    @GetMapping
    public ProfileResponse getProfile(@AuthenticationPrincipal String userId) {
        return profileService.getProfile(userId);
    }

    @PutMapping
    public ProfileResponse updateProfile(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid UpdateProfileRequest request) {
        return profileService.updateProfile(userId, request);
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteProfile(@AuthenticationPrincipal String userId) {
        profileService.deleteProfile(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/watchlist")
    public PageResponse<WatchlistMovieResponse> getWatchlist(
            @AuthenticationPrincipal String userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return watchlistService.getMovies(userId, page, size);
    }

    @GetMapping("/watchlist/ids")
    public List<String> getWatchlistIds(@AuthenticationPrincipal String userId) {
        return watchlistService.getMovieIds(userId);
    }

    @PutMapping("/watchlist/{movieId}")
    public ResponseEntity<Void> addToWatchlist(
            @AuthenticationPrincipal String userId,
            @PathVariable String movieId) {
        watchlistService.addMovie(userId, movieId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/watchlist/{movieId}")
    public ResponseEntity<Void> removeFromWatchlist(
            @AuthenticationPrincipal String userId,
            @PathVariable String movieId) {
        watchlistService.removeMovie(userId, movieId);
        return ResponseEntity.noContent().build();
    }
}
