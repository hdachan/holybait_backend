package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.AdminLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminLogRepository extends JpaRepository<AdminLog, Long> {

    List<AdminLog> findAllByOrderByIdDesc(Pageable pageable);
}
