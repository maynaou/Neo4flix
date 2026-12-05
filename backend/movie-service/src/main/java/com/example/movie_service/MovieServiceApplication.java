package com.example.movie_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.example.movie_service.config.TmdbKeysConfig;

@SpringBootApplication
@EnableConfigurationProperties(TmdbKeysConfig.class)

public class MovieServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(MovieServiceApplication.class, args);
	}

}
