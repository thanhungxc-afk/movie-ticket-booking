package com.cinema.movieticket.controller.staff;

import com.cinema.movieticket.entity.Role;
import com.cinema.movieticket.entity.User;
import com.cinema.movieticket.repository.RoleRepository;
import com.cinema.movieticket.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.HashSet;

@Controller
@RequestMapping("/staff/customers")
@RequiredArgsConstructor
public class StaffCustomerController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public String listCustomers(@RequestParam(defaultValue = "0") int page,
                                @RequestParam(required = false) String keyword,
                                Model model) {
        Page<User> customers;
        if (keyword != null && !keyword.trim().isEmpty()) {
            customers = userRepository.searchCustomers(keyword.trim(), PageRequest.of(page, 10, Sort.by("id").descending()));
        } else {
            customers = userRepository.findAllCustomers(PageRequest.of(page, 10, Sort.by("id").descending()));
        }

        model.addAttribute("customers", customers.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", customers.getTotalPages());
        model.addAttribute("keyword", keyword);
        return "staff/customers";
    }

    @PostMapping("/create")
    public String createCustomer(@RequestParam String username,
                                 @RequestParam String password,
                                 @RequestParam String fullName,
                                 @RequestParam String email,
                                 @RequestParam String phone,
                                 RedirectAttributes redirectAttributes) {
        try {
            if (userRepository.existsByUsername(username)) {
                throw new IllegalArgumentException("Username already exists!");
            }
            if (userRepository.existsByEmail(email)) {
                throw new IllegalArgumentException("Email already exists!");
            }

            Role customerRole = roleRepository.findByName("ROLE_CUSTOMER")
                    .orElseThrow(() -> new RuntimeException("ROLE_CUSTOMER not found"));

            User user = User.builder()
                    .username(username)
                    .password(passwordEncoder.encode(password))
                    .fullName(fullName)
                    .email(email)
                    .phone(phone)
                    .status("ACTIVE")
                    .roles(new HashSet<>(Collections.singletonList(customerRole)))
                    .build();

            userRepository.save(user);
            redirectAttributes.addFlashAttribute("successMessage", "Customer created successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/customers";
    }

    @PostMapping("/edit")
    public String editCustomer(@RequestParam Long id,
                               @RequestParam String fullName,
                               @RequestParam String email,
                               @RequestParam String phone,
                               RedirectAttributes redirectAttributes) {
        try {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));

            if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
                throw new IllegalArgumentException("Email already in use!");
            }

            user.setFullName(fullName);
            user.setEmail(email);
            user.setPhone(phone);
            userRepository.save(user);
            redirectAttributes.addFlashAttribute("successMessage", "Customer updated successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/customers";
    }

    @PostMapping("/toggle-status")
    public String toggleStatus(@RequestParam Long id, RedirectAttributes redirectAttributes) {
        try {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));

            if ("ACTIVE".equals(user.getStatus())) {
                user.setStatus("LOCKED");
                redirectAttributes.addFlashAttribute("successMessage", "Customer account locked.");
            } else {
                user.setStatus("ACTIVE");
                redirectAttributes.addFlashAttribute("successMessage", "Customer account activated.");
            }
            userRepository.save(user);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/customers";
    }
}
