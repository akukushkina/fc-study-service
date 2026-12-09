package com.platform.study.service.mapper;

import com.platform.study.service.entity.ReviewsEntity;
import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.response.SessionStateResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface StudyMapper {

    @Mapping(target = "sessionStatus", ignore = true)
    ReviewResponse mapToReviewResponse(ReviewsEntity entity);

    List<ReviewResponse> mapToReviewResponses(List<ReviewsEntity> entities);

    SessionStateResponse mapToSessionStateResponse(SessionEntity entity);
}
