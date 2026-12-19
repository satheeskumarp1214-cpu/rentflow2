package com.rentflow;
import com.rentflow.Models.AppUser;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.util.*;

public class Security {
  @Component public static class JwtService {
    final SecretKey key; final long hours;
    JwtService(@Value("${rentflow.jwt.secret}") String s,@Value("${rentflow.jwt.hours}") long h){ key=Keys.hmacShaKeyFor(s.getBytes()); hours=h; }
    String make(String user,String role){ return Jwts.builder().subject(user).claim("role",role)
      .expiration(new Date(System.currentTimeMillis()+hours*3600_000)).signWith(key).compact(); }
    Claims parse(String t){ return Jwts.parser().verifyWith(key).build().parseSignedClaims(t).getPayload(); } }

  @Component public static class JwtFilter extends OncePerRequestFilter { final JwtService jwt; JwtFilter(JwtService j){jwt=j;}
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain c) throws ServletException,IOException{
      String h=req.getHeader("Authorization");
      if(h!=null&&h.startsWith("Bearer ")){ try{ var cl=jwt.parse(h.substring(7));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(cl.getSubject(),null,
          List.of(new SimpleGrantedAuthority("ROLE_"+cl.get("role",String.class))))); }catch(Exception ignored){} }
      c.doFilter(req,res); } }

  @Configuration @EnableWebSecurity public static class Config {
    @Bean PasswordEncoder encoder(){ return new BCryptPasswordEncoder(); }
    @Bean SecurityFilterChain chain(HttpSecurity http,JwtFilter f) throws Exception {
      http.csrf(c->c.disable()).cors(Customizer.withDefaults())
        .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(e->e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
        .authorizeHttpRequests(a->a
          .requestMatchers("/api/auth/**").permitAll()
          .requestMatchers("/api/audit/**").hasRole("ADMIN")
          .requestMatchers("/api/invoices/**").hasAnyRole("ADMIN","MANAGER","FINANCE")
          .requestMatchers("/api/maintenance/**").hasAnyRole("ADMIN","MANAGER","MAINTENANCE")
          .requestMatchers(HttpMethod.GET,"/api/dashboard/**","/api/leases/**").hasAnyRole("ADMIN","MANAGER","FINANCE")
          .requestMatchers(HttpMethod.GET,"/api/**").hasAnyRole("ADMIN","MANAGER","FINANCE")
          .requestMatchers("/api/leases/*/deposit/**").hasAnyRole("ADMIN","MANAGER","FINANCE")
          .requestMatchers("/api/**").hasAnyRole("ADMIN","MANAGER")
          .anyRequest().denyAll())
        .addFilterBefore(f,UsernamePasswordAuthenticationFilter.class);
      return http.build(); }
    @Bean CorsConfigurationSource cors(){ var c=new CorsConfiguration(); c.setAllowedOrigins(List.of("http://localhost:5173","http://localhost:3000"));
      c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE")); c.setAllowedHeaders(List.of("*"));
      var s=new UrlBasedCorsConfigurationSource(); s.registerCorsConfiguration("/**",c); return s; }
    /** Demo users. Change these passwords before any real use. */
    @Bean CommandLineRunner seed(Api.UserRepo users,PasswordEncoder enc){ return a->{ if(users.count()>0) return;
      for(String[] u:new String[][]{{"admin","ADMIN"},{"manager","MANAGER"},{"finance","FINANCE"},{"staff","MAINTENANCE"}}){
        var x=new AppUser(); x.username=u[0]; x.role=u[1]; x.passwordHash=enc.encode("Rentflow@123"); users.save(x); } }; } }

  @RestController @RequestMapping("/api/auth") public static class Auth {
    final Api.UserRepo users; final PasswordEncoder enc; final JwtService jwt; Auth(Api.UserRepo u,PasswordEncoder e,JwtService j){users=u;enc=e;jwt=j;}
    public record Login(@NotBlank String username,@NotBlank String password){}
    @PostMapping("/login") public Map<String,String> login(@Valid @RequestBody Login l){
      var u=users.findByUsername(l.username()).filter(x->x.active&&enc.matches(l.password(),x.passwordHash))
        .orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid username or password"));
      return Map.of("token",jwt.make(u.username,u.role),"role",u.role); } }
}
