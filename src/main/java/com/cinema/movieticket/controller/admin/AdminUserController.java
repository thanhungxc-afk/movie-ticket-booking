package com.cinema.movieticket.controller.admin;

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

import java.util.HashSet;
import java.util.Set;

@Controller
@RequestMapping("/admin/staff")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    // ─── Danh sách nhân viên ───────────────────────────────────────────────
    @GetMapping
    public String listStaff(@RequestParam(defaultValue = "0") int page,
                            @RequestParam(required = false) String keyword,
                            Model model) {
        PageRequest pageRequest = PageRequest.of(page, 10, Sort.by("id").ascending());
        Page<User> staffPage;

        if (keyword != null && !keyword.trim().isEmpty()) {
            staffPage = userRepository.searchStaff(keyword.trim(), pageRequest);
        } else {
            staffPage = userRepository.findAllStaff(pageRequest);
        }

        model.addAttribute("staffList", staffPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", staffPage.getTotalPages());
        model.addAttribute("keyword", keyword);
        return "admin/staff/list";
    }

    // ─── Form thêm mới nhân viên ───────────────────────────────────────────
    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("staffUser", new User());
        model.addAttribute("isEdit", false);
        return "admin/staff/form";
    }

    // ─── Form chỉnh sửa nhân viên ──────────────────────────────────────────
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        User staff = userRepository.findById(id).orElse(null);
        if (staff == null) {
            ra.addFlashAttribute("errorMessage", "Staff not found.");
            return "redirect:/admin/staff";
        }
        model.addAttribute("staffUser", staff);
        model.addAttribute("isEdit", true);
        return "admin/staff/form";
    }

    // ─── Lưu nhân viên (tạo mới hoặc cập nhật) ────────────────────────────
    @PostMapping("/save")
    public String saveStaff(@RequestParam(required = false) Long id,
                            @RequestParam String username,
                            @RequestParam String fullName,
                            @RequestParam String email,
                            @RequestParam(required = false) String phone,
                            @RequestParam(required = false) String password,
                            RedirectAttributes ra) {
        try {
            User staff;
            if (id != null) {
                // Cập nhật nhân viên hiện tại
                staff = userRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Staff not found"));

                // Kiểm tra email trùng (bỏ qua email của chính mình)
                if (!staff.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
                    ra.addFlashAttribute("errorMessage", "Email already in use by another account.");
                    return "redirect:/admin/staff/edit/" + id;
                }

                staff.setFullName(fullName);
                staff.setEmail(email);
                staff.setPhone(phone);

                if (password != null && !password.trim().isEmpty()) {
                    staff.setPassword(passwordEncoder.encode(password));
                }
            } else {
                // Tạo mới nhân viên
                if (userRepository.existsByUsername(username)) {
                    ra.addFlashAttribute("errorMessage", "Username already exists.");
                    return "redirect:/admin/staff/create";
                }
                if (userRepository.existsByEmail(email)) {
                    ra.addFlashAttribute("errorMessage", "Email already in use.");
                    return "redirect:/admin/staff/create";
                }
                if (password == null || password.trim().isEmpty()) {
                    ra.addFlashAttribute("errorMessage", "Password is required for new staff.");
                    return "redirect:/admin/staff/create";
                }

                Role staffRole = roleRepository.findByName("ROLE_STAFF")
                        .orElseThrow(() -> new IllegalStateException("ROLE_STAFF not found in database"));

                Set<Role> roles = new HashSet<>();
                roles.add(staffRole);

                staff = User.builder()
                        .username(username)
                        .fullName(fullName)
                        .email(email)
                        .phone(phone)
                        .password(passwordEncoder.encode(password))
                        .status("ACTIVE")
                        .roles(roles)
                        .build();
            }

            userRepository.save(staff);
            ra.addFlashAttribute("successMessage", id != null ? "Staff updated successfully." : "Staff created successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/staff";
    }

    // ─── Khóa / Mở khóa tài khoản ─────────────────────────────────────────
    @PostMapping("/{id}/toggle-status")
    public String toggleStatus(@PathVariable Long id, RedirectAttributes ra) {
        try {
            User staff = userRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Staff not found"));

            String newStatus = "ACTIVE".equals(staff.getStatus()) ? "LOCKED" : "ACTIVE";
            staff.setStatus(newStatus);
            userRepository.save(staff);

            String msg = "ACTIVE".equals(newStatus) ? "Account unlocked successfully." : "Account locked successfully.";
            ra.addFlashAttribute("successMessage", msg);
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/staff";
    }

    // ─── Xóa nhân viên ─────────────────────────────────────────────────────
    @GetMapping("/{id}/delete")
    public String deleteStaff(@PathVariable Long id, RedirectAttributes ra) {
        try {
            userRepository.deleteById(id);
            ra.addFlashAttribute("successMessage", "Staff deleted successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Cannot delete staff: " + e.getMessage());
        }
        return "redirect:/admin/staff";
    }
}
