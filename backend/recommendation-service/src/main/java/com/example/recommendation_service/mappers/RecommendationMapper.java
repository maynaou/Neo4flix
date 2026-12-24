package com.example.recommendation_service.mappers;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import com.example.recommendation_service.dto.RecommendationItem;
import com.example.recommendation_service.dto.RecommendationRow;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RecommendationMapper {

    RecommendationItem toItem(RecommendationRow row);

    List<RecommendationItem> toItems(List<RecommendationRow> rows);
}
