package com.smartexpense;
import jakarta.persistence.*;
import jakarta.servlet.http.*;
import java.util.*;
import java.time.*;
import java.math.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.server.ResponseStatusException;

@Entity @Table(name="accounts") class Account { @Id @GeneratedValue Long id; @Column(unique=true,nullable=false) String email; String password; protected Account(){} }
@Entity @Table(name="entries") class Entry { @Id @GeneratedValue Long id; Long owner; String kind; long amount; String category; LocalDate day; @Column(length=300) String note; protected Entry(){} }
@Entity @Table(name="budgets",uniqueConstraints=@UniqueConstraint(columnNames={"owner","period"})) class Budget { @Id @GeneratedValue Long id; Long owner; String period; long amount; protected Budget(){} }
@RestController @RequestMapping("/api") @Transactional public class FinanceController {
 @PersistenceContext EntityManager em; private final PasswordEncoder encoder;
 public FinanceController(PasswordEncoder encoder){this.encoder=encoder;}
 @GetMapping("/csrf") Map<String,String> csrf(CsrfToken token){return Map.of("token",token.getToken());}
 static ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
 @ExceptionHandler(ResponseStatusException.class) ResponseEntity<?> failure(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()));}
 @ExceptionHandler({IllegalArgumentException.class,java.time.DateTimeException.class,ArithmeticException.class}) ResponseEntity<?> invalid(Exception e){return ResponseEntity.badRequest().body(Map.of("error","Invalid input. Check dates and amounts."));}
 @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class) ResponseEntity<?> duplicate(){return ResponseEntity.status(409).body(Map.of("error","Conflicting record"));}
 static String str(Map<String,Object> d,String k){return Objects.toString(d.get(k),"");}
 static long cents(String s){long n=new BigDecimal(s).movePointRight(2).longValueExact();if(n<=0||n>100000000000L)throw new IllegalArgumentException();return n;}
 static YearMonth month(String s){return YearMonth.parse(s);}
 Long uid(HttpServletRequest r){HttpSession s=r.getSession(false);if(s==null||s.getAttribute("uid")==null)throw error(HttpStatus.UNAUTHORIZED,"Please sign in");return (Long)s.getAttribute("uid");}
 @PostMapping({"/register","/login"}) Map<String,String> auth(@RequestBody Map<String,Object>d,HttpServletRequest r){String email=str(d,"email").trim().toLowerCase(Locale.ROOT), p=str(d,"password");if(!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||email.length()>254||p.length()<8||p.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw error(HttpStatus.BAD_REQUEST,"Valid email and password of 8–72 bytes required");var list=em.createQuery("select a from Account a where a.email=:e",Account.class).setParameter("e",email).getResultList();Account a;
 if(r.getRequestURI().endsWith("register")){if(!list.isEmpty())throw error(HttpStatus.CONFLICT,"Email already registered");a=new Account();a.email=email;a.password=encoder.encode(p);em.persist(a);em.flush();}else{if(list.isEmpty()||!encoder.matches(p,list.getFirst().password))throw error(HttpStatus.UNAUTHORIZED,"Invalid credentials");a=list.getFirst();}if(r.getSession(false)!=null)r.getSession(false).invalidate();r.getSession().setAttribute("uid",a.id);return Map.of("email",email);}
 @GetMapping("/me") Map<String,String> me(HttpServletRequest r){return Map.of("email",em.find(Account.class,uid(r)).email);}
 @PostMapping("/logout") Map<String,Boolean> logout(HttpServletRequest r){uid(r);r.getSession().invalidate();return ok();}
 static Map<String,Boolean> ok(){return Map.of("success",true);}
 Entry owned(Long id,Long u){Entry e=em.find(Entry.class,id);if(e==null||!u.equals(e.owner))throw error(HttpStatus.NOT_FOUND,"Transaction not found");return e;}
 @PostMapping("/transaction") Map<String,Boolean> save(@RequestBody Map<String,Object>d,HttpServletRequest r){Long u=uid(r);String id=str(d,"id"),kind=str(d,"kind"),cat=str(d,"category").trim(),note=str(d,"note");if(!Set.of("income","expense").contains(kind)||cat.isEmpty()||cat.length()>60||note.length()>300)throw new IllegalArgumentException();Entry e=id.isBlank()?new Entry():owned(Long.valueOf(id),u);e.owner=u;e.kind=kind;e.category=cat;e.note=note;e.amount=cents(str(d,"amount"));e.day=LocalDate.parse(str(d,"day"));if(id.isBlank())em.persist(e);return ok();}
 @PostMapping("/delete") Map<String,Boolean> delete(@RequestBody Map<String,Object>d,HttpServletRequest r){em.remove(owned(Long.valueOf(str(d,"id")),uid(r)));return ok();}
 List<Budget> budgets(Long u,String m){return em.createQuery("select b from Budget b where b.owner=:u and b.period=:m",Budget.class).setParameter("u",u).setParameter("m",m).getResultList();}
 @PostMapping("/budget") Map<String,Boolean> budget(@RequestBody Map<String,Object>d,HttpServletRequest r){Long u=uid(r);String m=month(str(d,"month")).toString();var bs=budgets(u,m);Budget b=bs.isEmpty()?new Budget():bs.getFirst();b.owner=u;b.period=m;b.amount=cents(str(d,"amount"));if(bs.isEmpty())em.persist(b);return ok();}
 @PostMapping("/sample") Map<String,Boolean> sample(@RequestBody Map<String,Object>d,HttpServletRequest r){Long u=uid(r);YearMonth m=month(str(d,"month"));String[] cats={"Salary","Food","Transport","Education"};long[] amounts={5000000,1200000,800000,500000};for(int i=0;i<4;i++){Entry e=new Entry();e.owner=u;e.kind=i==0?"income":"expense";e.amount=amounts[i];e.category=cats[i];e.day=m.atDay(i*2+1);e.note="Sample";em.persist(e);}return ok();}
 List<Entry> rows(Long u,YearMonth m){return em.createQuery("select e from Entry e where e.owner=:u and e.day>=:a and e.day<:b order by e.day desc,e.id desc",Entry.class).setParameter("u",u).setParameter("a",m.atDay(1)).setParameter("b",m.plusMonths(1).atDay(1)).getResultList();}
 @GetMapping("/dashboard") Map<String,Object> dashboard(@RequestParam String month,HttpServletRequest r){Long u=uid(r);YearMonth m=month(month);var bs=budgets(u,m.toString());return Map.of("budget",bs.isEmpty()?0:bs.getFirst().amount,"rows",rows(u,m).stream().map(e->Map.of("id",e.id,"kind",e.kind,"amount",e.amount,"category",e.category,"day",e.day.toString(),"note",e.note)).toList());}
 static String csv(String s){if(s.stripLeading().matches("(?s)^[=+@-].*"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
 @GetMapping("/export") ResponseEntity<String> export(@RequestParam String month,HttpServletRequest r){StringBuilder b=new StringBuilder("Date,Type,Category,Amount,Note\r\n");for(Entry e:rows(uid(r),month(month)))b.append(e.day).append(',').append(e.kind).append(',').append(csv(e.category)).append(',').append(BigDecimal.valueOf(e.amount,2)).append(',').append(csv(e.note)).append("\r\n");return ResponseEntity.ok().header("Content-Disposition","attachment; filename=transactions.csv").contentType(MediaType.parseMediaType("text/csv; charset=UTF-8")).body(b.toString());}
}
