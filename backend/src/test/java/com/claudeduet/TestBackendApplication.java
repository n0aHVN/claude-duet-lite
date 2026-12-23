package com.claudeduet;

import com.claudeduet.support.FakeGoogle;
import org.springframework.boot.SpringApplication;

/** Runs the application with a throwaway database and a fake Google that signs in Anna. */
public class TestBackendApplication {

	public static void main(String[] args) {
		new FakeGoogle().properties().forEach(System::setProperty);
		System.setProperty("spring.profiles.active", "test");
		SpringApplication.from(BackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
