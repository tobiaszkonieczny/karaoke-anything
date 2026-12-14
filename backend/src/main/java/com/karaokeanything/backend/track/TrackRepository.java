package com.karaokeanything.backend.track;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrackRepository extends JpaRepository<Track, UUID> {

	Optional<Track> findBySourceKey(String sourceKey);

	/**
	 * Locks the next track due for processing. SKIP LOCKED makes this safe even if
	 * several workers ever poll at the same time: each one gets a different row.
	 */
	@Query(value = """
			SELECT * FROM tracks
			WHERE status = 'QUEUED' AND queued_at <= now()
			ORDER BY queued_at
			LIMIT 1
			FOR UPDATE SKIP LOCKED
			""", nativeQuery = true)
	Optional<Track> lockNextQueued();

	@Query("SELECT t.id FROM Track t WHERE t.status = :status ORDER BY t.queuedAt")
	List<UUID> findIdsByStatusInQueueOrder(@Param("status") TrackStatus status);

	@Modifying(clearAutomatically = true)
	@Query("UPDATE Track t SET t.status = :to WHERE t.status = :from")
	int changeStatus(@Param("from") TrackStatus from, @Param("to") TrackStatus to);

	List<Track> findAllByOrderByCreatedAtDesc(Limit limit);

	@Query("""
			SELECT t FROM Track t
			WHERE lower(t.title) LIKE lower(concat('%', :q, '%'))
			   OR lower(t.artist) LIKE lower(concat('%', :q, '%'))
			ORDER BY t.createdAt DESC
			""")
	List<Track> search(@Param("q") String q, Limit limit);
}
