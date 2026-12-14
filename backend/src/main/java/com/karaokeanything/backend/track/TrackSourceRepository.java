package com.karaokeanything.backend.track;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackSourceRepository extends JpaRepository<TrackSource, UUID> {
}
