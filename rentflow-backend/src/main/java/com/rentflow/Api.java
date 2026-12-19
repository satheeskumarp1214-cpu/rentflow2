package com.rentflow;
import com.rentflow.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;

/** Repositories, audit helper and REST controllers (modular monolith: one package per domain can be split out later). */
public class Api {
  static ResponseStatusException bad(String m){ return new ResponseStatusException(HttpStatus.BAD_REQUEST,m); }
  static BigDecimal sum(Stream<BigDecimal> s){ return s.reduce(BigDecimal.ZERO,BigDecimal::add); }

  // ---------- repositories ----------
  public interface UserRepo extends JpaRepository<AppUser,Long>{ Optional<AppUser> findByUsername(String u); }
  public interface OwnerRepo extends JpaRepository<Owner,Long>{}
  public interface PropertyRepo extends JpaRepository<Property,Long>{ List<Property> findByOwnerId(Long id); }
  public interface UnitRepo extends JpaRepository<Unit,Long>{ long countByStatus(String s); List<Unit> findByPropertyId(Long id); }
  public interface TenantRepo extends JpaRepository<Tenant,Long>{}
  public interface LeaseRepo extends JpaRepository<Lease,Long>{ List<Lease> findByStatus(String s); List<Lease> findByUnitIdAndStatus(Long u,String s); List<Lease> findByTenantId(Long t); }
  public interface InvoiceRepo extends JpaRepository<Invoice,Long>{ List<Invoice> findByLeaseId(Long id); boolean existsByLeaseIdAndBillingMonth(Long l,String m); }
  public interface PaymentRepo extends JpaRepository<Payment,Long>{ List<Payment> findByInvoiceId(Long id); }
  public interface MaintRepo extends JpaRepository<MaintenanceRequest,Long>{}
  public interface DeductionRepo extends JpaRepository<DepositDeduction,Long>{ List<DepositDeduction> findByLeaseId(Long id); }
  public interface AuditRepo extends JpaRepository<AuditLog,Long>{}

  @Component public static class Audit { final AuditRepo r; Audit(AuditRepo r){this.r=r;}
    public void log(String action){ var a=new AuditLog(); var auth=SecurityContextHolder.getContext().getAuthentication();
      a.username=auth==null?"system":String.valueOf(auth.getPrincipal()); a.action=action; r.save(a); } }

  // ---------- generic CRUD (paginated list, get, create, update) ----------
  public static abstract class Crud<T>{ protected final JpaRepository<T,Long> r; protected final Audit audit; protected final String label;
    protected Crud(JpaRepository<T,Long> r,Audit audit,String label){this.r=r;this.audit=audit;this.label=label;}
    @GetMapping public Page<T> list(Pageable p){ return r.findAll(p); }
    @GetMapping("/{id}") public T get(@PathVariable Long id){ return r.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,label+" not found")); }
    @PostMapping public T create(@Valid @RequestBody T t){ var s=r.save(t); audit.log(label+" created"); return s; }
    @PutMapping("/{id}") public T update(@PathVariable Long id,@Valid @RequestBody T t) throws Exception{
      get(id); t.getClass().getField("id").set(t,id); var s=r.save(t); audit.log(label+" #"+id+" updated"); return s; } }

  @RestController @RequestMapping("/api/owners") public static class Owners extends Crud<Owner>{ final PropertyRepo props;
    Owners(OwnerRepo r,Audit a,PropertyRepo p){super(r,a,"Owner");props=p;}
    @GetMapping("/{id}/properties") public List<Property> portfolio(@PathVariable Long id){ return props.findByOwnerId(id); } }

  @RestController @RequestMapping("/api/properties") public static class Properties extends Crud<Property>{ final OwnerRepo owners;
    Properties(PropertyRepo r,Audit a,OwnerRepo o){super(r,a,"Property");owners=o;}
    @Override @PostMapping public Property create(@Valid @RequestBody Property p){ if(!owners.existsById(p.ownerId)) throw bad("Owner not found"); return super.create(p); } }

  @RestController @RequestMapping("/api/units") public static class Units extends Crud<Unit>{ final PropertyRepo props; final UnitRepo units;
    Units(UnitRepo r,Audit a,PropertyRepo p){super(r,a,"Unit");props=p;units=r;}
    @Override @PostMapping public Unit create(@Valid @RequestBody Unit u){ if(!props.existsById(u.propertyId)) throw bad("Property not found"); u.status="VACANT"; return super.create(u); }
    @GetMapping("/property/{id}") public List<Unit> byProperty(@PathVariable Long id){ return units.findByPropertyId(id); } }

  @RestController @RequestMapping("/api/tenants") public static class Tenants extends Crud<Tenant>{ final LeaseRepo leases;
    Tenants(TenantRepo r,Audit a,LeaseRepo l){super(r,a,"Tenant");leases=l;}
    @GetMapping("/{id}/leases") public List<Lease> history(@PathVariable Long id){ return leases.findByTenantId(id); } }

  @RestController @RequestMapping("/api/maintenance") public static class Maintenance extends Crud<MaintenanceRequest>{
    Maintenance(MaintRepo r,Audit a){super(r,a,"Maintenance request");}
    public record Update(@NotBlank String status,String assignedTo,String resolution,BigDecimal expense){}
    @PatchMapping("/{id}") public MaintenanceRequest progress(@PathVariable Long id,@Valid @RequestBody Update u){
      var m=get(id); if(!List.of("OPEN","ASSIGNED","IN_PROGRESS","RESOLVED","CLOSED").contains(u.status())) throw bad("Invalid status");
      m.status=u.status(); if(u.assignedTo()!=null) m.assignedTo=u.assignedTo(); if(u.resolution()!=null) m.resolution=u.resolution(); if(u.expense()!=null) m.expense=u.expense();
      audit.log("Maintenance #"+id+" -> "+u.status()); return r.save(m); } }

  // ---------- leases ----------
  @RestController @RequestMapping("/api/leases") public static class Leases{
    final LeaseRepo leases; final UnitRepo units; final InvoiceRepo invs; final DeductionRepo ded; final Audit audit;
    Leases(LeaseRepo l,UnitRepo u,InvoiceRepo i,DeductionRepo d,Audit a){leases=l;units=u;invs=i;ded=d;audit=a;}
    @GetMapping public Page<Lease> list(Pageable p){ return leases.findAll(p); }
    @GetMapping("/expiring") public List<Lease> expiring(@RequestParam(defaultValue="60") int days){
      return leases.findByStatus("ACTIVE").stream().filter(l->!l.endDate.isAfter(LocalDate.now().plusDays(days))).toList(); }

    @PostMapping @Transactional public Lease create(@Valid @RequestBody Lease l){
      var u=units.findById(l.unitId).orElseThrow(()->bad("Unit not found"));
      if(!"VACANT".equals(u.status)) throw bad("Only available units can be leased");
      if(!l.endDate.isAfter(l.startDate)) throw bad("End date must be after start date");
      if(leases.findByUnitIdAndStatus(u.id,"ACTIVE").stream().anyMatch(x->!x.startDate.isAfter(l.endDate)&&!x.endDate.isBefore(l.startDate)))
        throw bad("Unit already has an active lease in that period");
      l.id=null; l.status="ACTIVE"; u.status="OCCUPIED"; units.save(u);
      var s=leases.save(l); audit.log("Lease #"+s.id+" created for unit "+u.unitNo); return s; }

    public record Renew(@NotNull LocalDate newEndDate){}
    @PostMapping("/{id}/renew") @Transactional public Lease renew(@PathVariable Long id,@Valid @RequestBody Renew r){
      var l=find(id); if(!"ACTIVE".equals(l.status)) throw bad("Only active leases can be renewed");
      if(!r.newEndDate().isAfter(l.endDate)) throw bad("New end date must be after current end date");
      audit.log("Lease #"+id+" renewed "+l.endDate+" -> "+r.newEndDate()); l.endDate=r.newEndDate(); return leases.save(l); }

    @PostMapping("/{id}/terminate") @Transactional public Lease terminate(@PathVariable Long id){
      var l=find(id); if(!"ACTIVE".equals(l.status)) throw bad("Lease is not active");
      l.status="TERMINATED"; var u=units.findById(l.unitId).orElseThrow(); u.status="VACANT"; units.save(u);
      invs.findByLeaseId(id).stream().filter(i->i.dueDate.isAfter(LocalDate.now())&&i.paid.signum()==0).forEach(i->{i.cancelled=true;invs.save(i);});
      audit.log("Lease #"+id+" terminated; future invoices cancelled"); return leases.save(l); }

    // security deposit
    @GetMapping("/{id}/deposit") public Map<String,Object> deposit(@PathVariable Long id){
      var l=find(id); var d=ded.findByLeaseId(id); var total=sum(d.stream().map(x->x.amount));
      return Map.of("received",l.deposit,"deductions",d,"refundable",l.deposit.subtract(total)); }
    @PostMapping("/{id}/deposit/deductions") public DepositDeduction deduct(@PathVariable Long id,@Valid @RequestBody DepositDeduction d){
      var l=find(id); var used=sum(ded.findByLeaseId(id).stream().map(x->x.amount));
      if(d.amount.compareTo(l.deposit.subtract(used))>0) throw bad("Deduction exceeds refundable deposit");
      d.id=null; d.leaseId=id; audit.log("Deposit deduction "+d.amount+" on lease #"+id+": "+d.reason); return ded.save(d); }
    Lease find(Long id){ return leases.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Lease not found")); } }

  // ---------- invoices and payments ----------
  @RestController @RequestMapping("/api/invoices") public static class Invoices{
    final InvoiceRepo invs; final LeaseRepo leases; final PaymentRepo pays; final Audit audit;
    Invoices(InvoiceRepo i,LeaseRepo l,PaymentRepo p,Audit a){invs=i;leases=l;pays=p;audit=a;}
    @GetMapping public Page<Invoice> list(Pageable p){ return invs.findAll(p); }
    @GetMapping("/lease/{id}") public List<Invoice> byLease(@PathVariable Long id){ return invs.findByLeaseId(id); }

    @PostMapping("/generate") @Transactional public Map<String,Object> generate(@RequestParam String month){
      YearMonth ym; try{ ym=YearMonth.parse(month);}catch(Exception e){ throw bad("Month must look like 2026-12"); }
      int n=0;
      for(var l:leases.findByStatus("ACTIVE")){
        if(YearMonth.from(l.startDate).isAfter(ym)||YearMonth.from(l.endDate).isBefore(ym)) continue;
        if(invs.existsByLeaseIdAndBillingMonth(l.id,month)) continue;
        var i=new Invoice(); i.leaseId=l.id; i.billingMonth=month; i.dueDate=ym.atDay(l.dueDay); i.amount=l.monthlyRent; invs.save(i); n++; }
      audit.log("Generated "+n+" invoice(s) for "+month); return Map.of("month",month,"generated",n); }

    public record PayReq(@NotNull @Positive BigDecimal amount,@NotBlank String mode,String reference,LocalDate paidOn){}
    @PostMapping("/{id}/payments") @Transactional public Payment pay(@PathVariable Long id,@Valid @RequestBody PayReq r){
      var i=invs.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found"));
      if(i.cancelled) throw bad("Invoice is cancelled");
      if(r.amount().compareTo(i.getBalance())>0) throw bad("Amount exceeds outstanding balance of "+i.getBalance());
      var p=new Payment(); p.invoiceId=id; p.amount=r.amount(); p.mode=r.mode(); p.reference=r.reference(); p.paidOn=r.paidOn()==null?LocalDate.now():r.paidOn();
      i.paid=i.paid.add(r.amount()); invs.save(i); audit.log("Payment "+r.amount()+" recorded on invoice #"+id); return pays.save(p); }
    @GetMapping("/{id}/payments") public List<Payment> payments(@PathVariable Long id){ return pays.findByInvoiceId(id); }

    @GetMapping("/outstanding-by-tenant") public Map<Long,BigDecimal> outstanding(){
      Map<Long,BigDecimal> m=new LinkedHashMap<>();
      invs.findAll().stream().filter(i->!i.cancelled&&i.getBalance().signum()>0).forEach(i->{
        var t=leases.findById(i.leaseId).map(l->l.tenantId).orElse(0L); m.merge(t,i.getBalance(),BigDecimal::add); });
      return m; } }

  // ---------- dashboard and audit ----------
  @RestController @RequestMapping("/api/dashboard") public static class Dashboard{
    final PropertyRepo props; final UnitRepo units; final LeaseRepo leases; final InvoiceRepo invs; final PaymentRepo pays; final MaintRepo maint;
    Dashboard(PropertyRepo p,UnitRepo u,LeaseRepo l,InvoiceRepo i,PaymentRepo y,MaintRepo m){props=p;units=u;leases=l;invs=i;pays=y;maint=m;}
    @GetMapping public Map<String,Object> get(){
      var m=YearMonth.now().toString(); var today=LocalDate.now(); var d=new LinkedHashMap<String,Object>();
      var inv=invs.findAll().stream().filter(i->!i.cancelled).toList(); var active=leases.findByStatus("ACTIVE");
      d.put("properties",props.count()); d.put("units",units.count()); d.put("occupiedUnits",units.countByStatus("OCCUPIED")); d.put("vacantUnits",units.countByStatus("VACANT"));
      d.put("activeLeases",active.size()); d.put("expiringIn60Days",active.stream().filter(l->!l.endDate.isAfter(today.plusDays(60))).count());
      d.put("billedThisMonth",sum(inv.stream().filter(i->m.equals(i.billingMonth)).map(i->i.amount)));
      d.put("collectedThisMonth",sum(pays.findAll().stream().filter(p->YearMonth.from(p.paidOn).toString().equals(m)).map(p->p.amount)));
      d.put("outstandingRent",sum(inv.stream().map(Invoice::getBalance)));
      d.put("overdueInvoices",inv.stream().filter(i->i.dueDate.isBefore(today)&&i.getBalance().signum()>0).count());
      d.put("openMaintenance",maint.findAll().stream().filter(x->!"CLOSED".equals(x.status)).count()); return d; } }

  @RestController @RequestMapping("/api/audit") public static class AuditApi{ final AuditRepo r; AuditApi(AuditRepo r){this.r=r;}
    @GetMapping public Page<AuditLog> list(@PageableDefault(size=50,sort="id",direction=Sort.Direction.DESC) Pageable p){ return r.findAll(p); } }
}
