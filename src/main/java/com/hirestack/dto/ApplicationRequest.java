package com.hirestack.dto; import jakarta.validation.constraints.*; import java.time.LocalDate; public record ApplicationRequest(@NotNull Long cvId,String coverLetter,LocalDate availableFrom){}
