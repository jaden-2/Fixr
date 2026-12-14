package com.inspaya.fixr.mapper;

import com.inspaya.fixr.dtos.*;
import com.inspaya.fixr.entities.report.Report;
import com.inspaya.fixr.entities.report.ReportMedia;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;
import java.util.Objects;

@Mapper(componentModel = "spring", uses = {UserMapper.class, MediaMapper.class})
public interface ReportMapper {

    /**
     * Converts the Report entity into a DTO for account owner*/
    @Mapping(target = "category", ignore = true)
    UserReportResponseDto convertToUserReportResponse(Report report);

    /** Converts the Report entity into a feed that would be viewed publicly */
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "upvoteCount", ignore = true)
    @Mapping(target = "downvoteCount", ignore = true)
    @Mapping(target = "viewerVote", ignore = true)
    ReportFeedResponseDto convertToFeed(Report report);

    List<UserReportResponseDto> convertToUserReportResponses(List<Report> reports);
    List<ReportFeedResponseDto> convertToReportFeedResponses(List<Report> reports);

    @AfterMapping
    default void updateUserReportResponse(Report report, @MappingTarget UserReportResponseDto reportResponseDto){
        reportResponseDto.setLocation( convertToLocation(report));
        reportResponseDto.setCategory(report.getCategory().getName());
    }

    @AfterMapping
    default void updateFeedReportResponse(Report report, @MappingTarget ReportFeedResponseDto feedDto){
        feedDto.setLocation( convertToLocation(report) );
        feedDto.setCategory( report.getCategory().getName() );
        if (Boolean.TRUE.equals(report.getIsAnonymous())) {
            feedDto.setReporter(new MinimalFixrUserDetails(anonymousUsername(report), null));
        }else{
            feedDto.setReporter(new MinimalFixrUserDetails(report.getReporter().getUsername(), report.getReporter().getCredibilityScore()));
        }
    }

    /** Creates a stable, display-only identity that cannot resolve to a FixrUser account. */
    default String anonymousUsername(Report report) {
        return "anonymous-" + report.getReportId().toString().substring(0, 6);
    }

    default LocationDto convertToLocation(Report report){
        CoordinateDto coordinate = new CoordinateDto(report.getCoordinate().getCoordinate().y,
                report.getCoordinate().getCoordinate().x);

        return new LocationDto(coordinate, report.getState().getName(), report.getLga().getName(),
                report.getCity() == null? "": report.getCity().getName());
    }
}
