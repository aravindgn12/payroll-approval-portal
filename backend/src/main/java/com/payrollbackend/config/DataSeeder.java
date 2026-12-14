package com.payrollbackend.config;

import com.payrollbackend.model.Account;
import com.payrollbackend.repository.US7_AccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "demo.seed", havingValue = "true")
public class DataSeeder {

    @Bean
    CommandLineRunner seedAccounts(US7_AccountRepository US7AccountRepository) {
        return args -> {
            if (US7AccountRepository.count() == 0) {
                Account inr = new Account();
                inr.setName("INR demo account");
                inr.setBank("Example Bank");
                inr.setNumber("DEMO-INR");
                inr.setCurrency("INR");
                inr.setDescription("Synthetic payroll funds");
                inr.setBalance(new BigDecimal("1000000.00"));
                inr.setLastUpdated(LocalDateTime.now());

                Account usd = new Account();
                usd.setName("USD demo account");
                usd.setBank("Example Bank");
                usd.setNumber("DEMO-USD");
                usd.setCurrency("USD");
                usd.setDescription("Synthetic payroll funds");
                usd.setBalance(new BigDecimal("500000.00"));
                usd.setLastUpdated(LocalDateTime.now());

                Account eur = new Account();
                eur.setName("EUR demo account");
                eur.setBank("Example Bank");
                eur.setNumber("DEMO-EUR");
                eur.setCurrency("EUR");
                eur.setDescription("Synthetic payroll funds");
                eur.setBalance(new BigDecimal("300000.00"));
                eur.setLastUpdated(LocalDateTime.now());

                US7AccountRepository.save(inr);
                US7AccountRepository.save(usd);
                US7AccountRepository.save(eur);
            }
        };
    }
}
