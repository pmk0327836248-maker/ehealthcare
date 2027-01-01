package com.ehealthcare.ehealthcare.service.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Chỉ nhận trường cho phép sửa. Không bind trực tiếp entity, tồn kho hay người ghi log. */
public final class AdminForms {
    private AdminForms() {}
    private static final String CODE = "[A-Z0-9_-]{1,15}";
    private static final String SHORT_CODE = "[A-Z0-9_-]{1,10}";

    public record Doctor(@NotBlank @Pattern(regexp=CODE) String id,
                         @NotBlank @Size(max=100) String name,
                         @NotBlank @Size(max=50) String degree,
                         @NotBlank @Pattern(regexp=SHORT_CODE) String specialty,
                         @NotBlank @Pattern(regexp="[A-Z0-9_.-]{1,15}") String room,
                         @NotBlank @Pattern(regexp="0[0-9]{9}", message="Số điện thoại cần 10 chữ số, bắt đầu bằng 0.") String phone,
                         @Email @Size(max=100) String email,
                         @Size(max=255) String notes, @NotNull Boolean working) {}

    public record Duty(Integer id, @NotNull LocalDate day,
                       @NotBlank @Pattern(regexp=SHORT_CODE) String shift,
                       @NotBlank @Pattern(regexp=CODE) String doctor,
                       @NotBlank @Pattern(regexp="[A-Z0-9_.-]{1,15}") String room) {}

    public record Specialty(@NotBlank @Pattern(regexp=SHORT_CODE) String id,
                            @NotBlank @Size(max=100) String name,
                            @NotNull @PositiveOrZero @Digits(integer=18, fraction=0) BigDecimal price) {}

    public record Medicine(@NotBlank @Pattern(regexp=CODE) String id,
                           @NotBlank @Size(max=150) String name,
                           @NotBlank @Size(max=30) String unit,
                           @PositiveOrZero Integer initialStock,
                           @NotNull @PositiveOrZero @Digits(integer=18, fraction=0) BigDecimal price) {}

    public record Shift(@NotBlank @Pattern(regexp=SHORT_CODE) String id,
                        @NotNull LocalTime start, @NotNull LocalTime end, Boolean confirmMove) {}

    public record ShiftRow(@Pattern(regexp=SHORT_CODE) String id, @NotBlank @Size(max=50) String name,
                           @NotNull LocalTime start, @NotNull LocalTime end) {}

    public record Configuration(@NotBlank String revision, @NotEmpty List<@NotNull @Valid ShiftRow> shifts,
                                @NotNull List<@NotBlank String> removed, boolean confirmMove,
                                @NotNull List<@NotNull @Valid Insurance> plans) {}

    public record Insurance(@NotBlank @Pattern(regexp=SHORT_CODE) String id,
                            @NotNull @PositiveOrZero @Digits(integer=18, fraction=0) BigDecimal fee,
                            @NotNull @PositiveOrZero @Max(100) @Digits(integer=3, fraction=2) BigDecimal percent,
                            @NotNull @PositiveOrZero @Digits(integer=18, fraction=0) BigDecimal cap) {}
}
