package com.rentflow;
import com.rentflow.Models.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.*;

/** Loads sample Chennai data on first start so the app looks alive. Turn off with rentflow.demo-data=false. */
@Component
public class DemoData implements CommandLineRunner {
  final Api.OwnerRepo owners; final Api.PropertyRepo props; final Api.UnitRepo units; final Api.TenantRepo tenants;
  final Api.LeaseRepo leases; final Api.InvoiceRepo invs; final Api.PaymentRepo pays; final Api.MaintRepo maint; final boolean on;

  DemoData(Api.OwnerRepo o,Api.PropertyRepo p,Api.UnitRepo u,Api.TenantRepo t,Api.LeaseRepo l,Api.InvoiceRepo i,Api.PaymentRepo y,Api.MaintRepo m,
           @Value("${rentflow.demo-data:true}") boolean on){ owners=o;props=p;units=u;tenants=t;leases=l;invs=i;pays=y;maint=m;this.on=on; }

  Owner owner(String n,String ph,String e,String photo){ var x=new Owner(); x.name=n; x.phone=ph; x.email=e; x.photoUrl=photo; return owners.save(x); }
  Property prop(String n,Long o,String c,String a,String img){ var x=new Property(); x.name=n; x.ownerId=o; x.category=c; x.address=a; x.imageUrl=img; return props.save(x); }
  Unit unit(Long p,String no,int fl,int area,int rent,boolean occ){ var x=new Unit(); x.propertyId=p; x.unitNo=no; x.floor=fl; x.areaSqFt=area; x.monthlyRent=BigDecimal.valueOf(rent); x.status=occ?"OCCUPIED":"VACANT"; return units.save(x); }
  Tenant tenant(String n,String ph,String photo){ var x=new Tenant(); x.name=n; x.phone=ph; x.photoUrl=photo; return tenants.save(x); }
  Lease lease(Tenant t,Unit u,int monthsAgo,int months,int dep){ var l=new Lease(); l.tenantId=t.id; l.unitId=u.id;
    l.startDate=LocalDate.now().minusMonths(monthsAgo).withDayOfMonth(1); l.endDate=l.startDate.plusMonths(months).minusDays(1);
    l.monthlyRent=u.monthlyRent; l.deposit=BigDecimal.valueOf(dep); l.agreementRef="AGR/"+LocalDate.now().getYear()+"/"+(100+u.id); return leases.save(l); }
  void bill(Lease l,int monthsBack,int paid){ var ym=YearMonth.now().minusMonths(monthsBack); var i=new Invoice();
    i.leaseId=l.id; i.billingMonth=ym.toString(); i.dueDate=ym.atDay(l.dueDay); i.amount=l.monthlyRent; i.paid=BigDecimal.valueOf(paid); i=invs.save(i);
    if(paid>0){ var p=new Payment(); p.invoiceId=i.id; p.amount=i.paid; p.mode="UPI"; p.reference="UPI"+(1000+i.id);
      p.paidOn=i.dueDate.isAfter(LocalDate.now())?LocalDate.now():i.dueDate; pays.save(p); } }
  void ticket(Unit u,String cat,String d,String pri,String st,String who){ var m=new MaintenanceRequest(); m.unitId=u.id; m.category=cat; m.description=d; m.priority=pri; m.status=st; m.assignedTo=who; maint.save(m); }

  @Override public void run(String... args){
    if(!on||owners.count()>0) return;
    String men="https://randomuser.me/api/portraits/men/", women="https://randomuser.me/api/portraits/women/";
    String img="https://loremflickr.com/640/400/";
    var o1=owner("Rajesh Kumar","98410 22110","rajesh@example.com",men+"32.jpg");
    var o2=owner("Meena Iyer","99620 55873","meena@example.com",women+"44.jpg");
    var o3=owner("Suresh Venkatesh","98400 66789","suresh.v@example.com",men+"75.jpg");
    var p1=prop("Marina Heights",o1.id,"RESIDENTIAL","Besant Avenue, Adyar, Chennai",img+"apartment,building?lock=11");
    var p2=prop("Tidel Business Park, Block B",o2.id,"COMMERCIAL","Rajiv Gandhi Salai, Taramani, Chennai",img+"office,building?lock=12");
    var p3=prop("Lakeview Residency",o1.id,"RESIDENTIAL","Velachery, Chennai",img+"apartment,balcony?lock=13");
    var p4=prop("Skyline Towers",o3.id,"COMMERCIAL","Guindy Industrial Estate Road, Guindy, Chennai",img+"skyscraper?lock=14");
    var p5=prop("Green Meadows Villas",o2.id,"RESIDENTIAL","East Coast Road, Neelankarai, Chennai",img+"villa,house?lock=15");
    var p6=prop("Anna Nagar Plaza",o3.id,"COMMERCIAL","2nd Avenue, Anna Nagar, Chennai",img+"shopping,mall?lock=16");
    var u1=unit(p1.id,"A-101",1,950,28000,true); var u2=unit(p1.id,"A-102",1,1100,32000,true); unit(p1.id,"A-201",2,1250,36000,false);
    var u4=unit(p2.id,"B-310",3,1800,95000,true); unit(p2.id,"B-402",4,2400,125000,false); var u6=unit(p3.id,"C-12",1,800,22000,true);
    var u7=unit(p4.id,"S-1201",12,2200,110000,true); unit(p4.id,"S-1202",12,2200,110000,false);
    var u9=unit(p5.id,"V-01",0,2400,55000,true); unit(p5.id,"V-02",0,2600,60000,false);
    var u11=unit(p6.id,"P-G1",0,900,70000,true); unit(p6.id,"P-101",1,1500,60000,false);
    var t1=tenant("Anita Sharma","98840 11223",women+"65.jpg"); var t2=tenant("Karthik Raman","97910 44556",men+"46.jpg");
    var t3=tenant("Brightwave Analytics Pvt Ltd","44 2434 9000",null); var t4=tenant("Farhan Ali","90030 77881",men+"12.jpg");
    var t5=tenant("Priya Natarajan","98411 90012",women+"26.jpg"); var t6=tenant("Vikram Singh","99401 33458",men+"52.jpg");
    var t7=tenant("Zenith Legal Associates","44 2815 7700",null);
    var l1=lease(t1,u1,10,12,84000); var l2=lease(t2,u2,6,12,96000); var l3=lease(t3,u4,8,36,570000); var l4=lease(t4,u6,4,12,66000);
    var l5=lease(t5,u9,5,24,165000); var l6=lease(t6,u7,3,36,660000); var l7=lease(t7,u11,7,24,210000);
    bill(l1,1,28000); bill(l1,0,0); bill(l2,1,32000); bill(l2,0,20000); bill(l3,1,95000); bill(l3,0,95000); bill(l4,1,0); bill(l4,0,0);
    bill(l5,1,55000); bill(l5,0,55000); bill(l6,1,110000); bill(l6,0,0); bill(l7,1,70000); bill(l7,0,70000);
    ticket(u2,"Plumbing","Kitchen tap leaking","MEDIUM","ASSIGNED","Suresh");
    ticket(u4,"Electrical","AC tripping in conference room","HIGH","IN_PROGRESS","Lakshmi");
    ticket(u1,"Civil","Seepage on bedroom wall","LOW","OPEN",null);
  }
}
