package com.example.sbd_modul2_kel62;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = "com.example.*")
public class SbdModul2Kel62Application {

	public static void main(String[] args) {
		SpringApplication.run(SbdModul2Kel62Application.class, args);
	}

}
