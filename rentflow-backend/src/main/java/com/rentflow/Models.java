package com.rentflow;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;

/** All JPA entities. Public fields keep the project short and readable. */
public class Models {
  @Entity public static class AppUser { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(unique=true) public String username; public String passwordHash; public String role; public boolean active=true; }

  @Entity public static class Owner { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotBlank public String name; @NotBlank public String phone; public String email; public String status="ACTIVE"; @Column(length=1000) public String photoUrl; }

  @Entity public static class Property { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotBlank public String name; @NotNull public Long ownerId;
    @Pattern(regexp="RESIDENTIAL|COMMERCIAL") public String category; @NotBlank public String address; @Column(length=1000) public String imageUrl; }

  @Entity public static class Unit { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotNull public Long propertyId; @NotBlank public String unitNo; public Integer floor; public Integer areaSqFt;
    @NotNull @Positive public BigDecimal monthlyRent; public String status="VACANT"; }

  @Entity public static class Tenant { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotBlank public String name; @NotBlank public String phone; public String email; public String status="ACTIVE"; @Column(length=1000) public String photoUrl; }

  @Entity public static class Lease { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotNull public Long tenantId; @NotNull public Long unitId; @NotNull public LocalDate startDate; @NotNull public LocalDate endDate;
    @NotNull @Positive public BigDecimal monthlyRent; @NotNull @PositiveOrZero public BigDecimal deposit;
    @Min(1) @Max(28) public int dueDay=5; public String agreementRef; public String status="ACTIVE"; }

  @Entity public static class Invoice { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long leaseId; public String billingMonth; public LocalDate dueDate; public BigDecimal amount;
    public BigDecimal paid=BigDecimal.ZERO; public boolean cancelled=false;
    public BigDecimal getBalance(){ return amount.subtract(paid); }
    public String getStatus(){ if(cancelled) return "CANCELLED"; if(getBalance().signum()==0) return "PAID";
      if(dueDate.isBefore(LocalDate.now())) return "OVERDUE"; return paid.signum()>0 ? "PARTIALLY_PAID" : "PENDING"; } }

  @Entity public static class Payment { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long invoiceId; public BigDecimal amount; public String mode; public String reference; public LocalDate paidOn; }

  @Entity public static class MaintenanceRequest { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @NotNull public Long unitId; @NotBlank public String category; @NotBlank public String description;
    public String priority="MEDIUM"; public String status="OPEN"; public String assignedTo; public String resolution; public BigDecimal expense; }

  @Entity public static class DepositDeduction { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long leaseId; @NotBlank public String reason; @NotNull @Positive public BigDecimal amount; }

  @Entity public static class AuditLog { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public LocalDateTime at=LocalDateTime.now(); public String username; @Column(length=500) public String action; }
}
