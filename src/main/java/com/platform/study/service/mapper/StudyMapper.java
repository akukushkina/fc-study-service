package com.platform.study.service.mapper;

import com.platform.study.service.entity.ReviewsEntity;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.sm2.Sm2UpdateResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface StudyMapper {
    @Mapping(target = "sessionStatus", ignore = true)
    ReviewResponse mapToReviewResponse(ReviewsEntity entity);

}
