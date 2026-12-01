package com.moema.tessel.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GapFileRepository extends JpaRepository<GapFile, Long> {
}
