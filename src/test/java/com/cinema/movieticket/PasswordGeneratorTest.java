package com.cinema.movieticket;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordGeneratorTest {
    @Test
    public void generatePassword() {
        System.out.println("BCRYPT_HASH: " + new BCryptPasswordEncoder().encode("1"));
    }
}
