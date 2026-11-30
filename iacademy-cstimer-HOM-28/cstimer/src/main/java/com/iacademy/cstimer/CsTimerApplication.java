package com.iacademy.cstimer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CsTimerApplication {

	public static void main(String[] args) throws IOException {
		// The SQLite driver creates the database file but not its folder, so create ./data first.
		Files.createDirectories(Path.of("data"));
		SpringApplication.run(CsTimerApplication.class, args);
	}

}
