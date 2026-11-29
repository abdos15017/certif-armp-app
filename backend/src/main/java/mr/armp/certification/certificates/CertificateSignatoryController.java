package mr.armp.certification.certificates;
import java.io.IOException;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
@RestController
@RequestMapping("/api/v1/certificate-signatory")
class CertificateSignatoryController {
 private final CertificateSignatory service;
 CertificateSignatoryController(CertificateSignatory service){this.service=service;}
 @GetMapping View read(){return view(service.current());}
 @GetMapping("/history") ResponseEntity<CertificateSignatory.HistoryPage> history(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.history(page,size));}
 @GetMapping("/history/{id}/signature") ResponseEntity<byte[]> historicalSignature(@PathVariable String id){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(service.signature(id));}
 @GetMapping("/signature") ResponseEntity<byte[]> signature(){var s=service.current();return s==null?ResponseEntity.notFound().build():ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(s.signature());}
 @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 View save(@AuthenticationPrincipal(expression="id") String actor,@RequestParam String name,@RequestParam(required=false) String expectedId,@RequestParam MultipartFile file)throws IOException{
  if(file.getSize()>2_000_000) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST);
  return view(service.save(actor,name,file.getBytes(),expectedId));
 }
 private View view(CertificateSignatory.Snapshot s){return s==null?new View(null,""):new View(s.id(),s.name());}
 record View(String id,String name){}
}
