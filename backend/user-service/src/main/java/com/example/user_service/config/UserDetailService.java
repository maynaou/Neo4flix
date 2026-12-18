package com.example.user_service.config;

import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.user_service.entities.Auth;
import com.example.user_service.repository.AuthRepository;

@Service
public class UserDetailService implements UserDetailsService {
    
    private AuthRepository authRepository;

    public UserDetailService(AuthRepository authRepository) {
         this.authRepository = authRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) {
          String normalizedIdentifier = identifier.trim();
          Auth user = authRepository.findByEmail(normalizedIdentifier.toLowerCase(Locale.ROOT))
            .or(() -> authRepository.findByUsername(normalizedIdentifier))
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));
          return new CustomUserDetails(user);
    }
}
