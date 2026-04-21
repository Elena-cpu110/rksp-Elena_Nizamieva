package ru.rksp.nizamieva.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.rksp.nizamieva.entity.RawEvent;

@Repository
public interface RawEventRepository extends JpaRepository<RawEvent, Long> {
}

