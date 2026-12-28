package com.hirestack.repository;

import com.hirestack.entity.EmailLog;
import org.springframework.data.jpa.repository.*;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {
}
