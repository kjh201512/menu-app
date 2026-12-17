package com.menuapp.recommendation;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface RecommendationLogRepository extends JpaRepository<RecommendationLog,Long> {
    @Query("select l from RecommendationLog l join fetch l.menu m join fetch m.restaurant where l.user.id = :userId and l.sessionId = :sessionId")
    List<RecommendationLog> findSession(@Param("userId") Long userId, @Param("sessionId") String sessionId);
    @Query("select m.id, m.category, count(l) from RecommendationLog l join l.menu m where l.user.id = :userId and l.status = :status and l.createdAt >= :since group by m.id, m.category")
    List<Object[]> countRejected(@Param("userId") Long userId, @Param("status") RecommendationLog.Status status, @Param("since") Instant since);
}