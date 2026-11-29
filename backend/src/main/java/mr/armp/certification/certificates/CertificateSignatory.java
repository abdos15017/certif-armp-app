package mr.armp.certification.certificates;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import mr.armp.certification.audit.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Service
public class CertificateSignatory {
 private final JdbcTemplate jdbc; private final AuditLog audit;
 public CertificateSignatory(JdbcTemplate jdbc, AuditLog audit) { this.jdbc=jdbc;this.audit=audit; }
 public Snapshot current() {
  return jdbc.query("SELECT BIN_TO_UUID(s.id),s.president_name,s.signature FROM certificate_signatories s JOIN certificate_signatory_current c ON c.signatory_id=s.id",(r,i)->new Snapshot(r.getString(1),r.getString(2),r.getBytes(3))).stream().findFirst().orElse(null);
 }
 public Snapshot forAttempt(String attempt) {
  return jdbc.query("SELECT BIN_TO_UUID(s.id),s.president_name,s.signature FROM certificate_signatories s JOIN test_certificates c ON c.signatory_id=s.id WHERE c.attempt_id=UUID_TO_BIN(?)",(r,i)->new Snapshot(r.getString(1),r.getString(2),r.getBytes(3)),attempt).stream().findFirst().orElse(null);
 }
 public HistoryPage history(int page, int size) {
  if(page<0 || page>100000 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var items=jdbc.query("SELECT BIN_TO_UUID(s.id),s.president_name,s.created_at,(c.signatory_id IS NOT NULL) FROM certificate_signatories s LEFT JOIN certificate_signatory_current c ON c.signatory_id=s.id ORDER BY s.created_at DESC,s.id DESC LIMIT ? OFFSET ?",
   (r,i)->new HistoryEntry(r.getString(1),r.getString(2),r.getTimestamp(3).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC),r.getBoolean(4)),size,page*size);
  return new HistoryPage(items,jdbc.queryForObject("SELECT COUNT(*) FROM certificate_signatories",Long.class));
 }
 public byte[] signature(String id) {
  try { UUID.fromString(id); } catch(IllegalArgumentException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST);}
  return jdbc.query("SELECT signature FROM certificate_signatories WHERE id=UUID_TO_BIN(?)",(r,i)->r.getBytes(1),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
 public record HistoryEntry(String id,String name,java.time.Instant createdAt,boolean current) {}
 public record HistoryPage(List<HistoryEntry> items,long total) {}
 @Transactional public Snapshot save(String actor,String name,byte[] bytes,String expectedId) {
  if(name==null || name.isBlank() || name.length()>200 || bytes.length==0 || bytes.length>2_000_000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  byte[] normalized;
  try(var input=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
   var readers=ImageIO.getImageReaders(input);
   if(!readers.hasNext()) throw new IOException();
   var reader=readers.next();
   try {
    reader.setInput(input);
    if(!List.of("png","jpeg","jpg").contains(reader.getFormatName().toLowerCase(Locale.ROOT)) || reader.getWidth(0)>3000 || reader.getHeight(0)>3000) throw new IOException();
    var image=reader.read(0);var out=new ByteArrayOutputStream();ImageIO.write(image,"png",out);normalized=out.toByteArray();
   } finally {reader.dispose();}
  } catch(IOException | IllegalArgumentException e) {throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Image PNG/JPEG invalide");}
  String previous=jdbc.queryForObject("SELECT BIN_TO_UUID(signatory_id) FROM certificate_signatory_current WHERE singleton=1 FOR UPDATE",String.class);
  if(!Objects.equals(previous,expectedId==null || expectedId.isBlank()?null:expectedId)) throw new ResponseStatusException(HttpStatus.CONFLICT);
  String id=UUID.randomUUID().toString();
  jdbc.update("INSERT INTO certificate_signatories(id,president_name,signature,created_by) VALUES(UUID_TO_BIN(?),?,?,UUID_TO_BIN(?))",id,name.strip(),normalized,actor);
  jdbc.update("UPDATE certificate_signatory_current SET signatory_id=UUID_TO_BIN(?) WHERE singleton=1",id);
  audit.append(actor,AuditLog.Action.SIGNATORY_UPDATED,id,null);
  return new Snapshot(id,name.strip(),normalized);
 }
 public record Snapshot(String id,String name,byte[] signature) {}
}
