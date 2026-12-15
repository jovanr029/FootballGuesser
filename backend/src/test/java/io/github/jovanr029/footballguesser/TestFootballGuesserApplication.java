package io.github.jovanr029.footballguesser;

import org.springframework.boot.SpringApplication;

public class TestFootballGuesserApplication {

	public static void main(String[] args) {
		SpringApplication.from(FootballGuesserApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
