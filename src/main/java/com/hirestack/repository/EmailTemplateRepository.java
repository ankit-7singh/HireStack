package com.hirestack.repository;

import com.hirestack.entity.EmailTemplate;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {
    Optional<EmailTemplate> findByCode(String code);
}
