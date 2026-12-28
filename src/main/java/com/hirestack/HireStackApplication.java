package com.hirestack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class HireStackApplication {
  public static void main(String[] args) { SpringApplication.run(HireStackApplication.class, args); }
}
