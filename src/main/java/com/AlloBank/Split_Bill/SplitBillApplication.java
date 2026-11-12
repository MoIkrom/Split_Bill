package com.AlloBank.Split_Bill;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SplitBillApplication {

	public static void main(String[] args) {
		SpringApplication.run(SplitBillApplication.class, args);
	}

}
