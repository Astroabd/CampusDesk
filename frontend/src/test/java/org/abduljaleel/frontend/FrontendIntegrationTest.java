package org.abduljaleel.frontend;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"spring.config.location=classpath:application-test.yaml",
        "app.contact-email=project-owner@example.test", "app.controller-name=CampusDesk test owner"})
class FrontendIntegrationTest {
    static final String LEARNER = "11111111-1111-4111-8111-111111111111";
    static final String SUPPORT = "22222222-2222-4222-8222-222222222222";
    static final String TICKET = "33333333-3333-4333-8333-333333333333";
    static final String GUIDE = "44444444-4444-4444-8444-444444444444";
    static final String OTHER_SUPPORT = "55555555-5555-4555-8555-555555555555";
    static final String NOW = "2026-10-10T09:10:00";
    static final JsonMapper mapper = JsonMapper.builder().build();
    static final HttpServer gateway = startGateway();
    static final List<String> calls = new CopyOnWriteArrayList<>();
    static volatile String failurePath = "";
    static volatile int failureStatus = 0;
    static volatile String historyActor = LEARNER;
    static volatile String ticketStatus = "OPEN", guideStatus = "DRAFT", lastBody = "", lastQuery = "", lastAuthorization = "";
    @LocalServerPort int port;
    HttpClient client;

    @DynamicPropertySource static void gatewayUrl(DynamicPropertyRegistry registry) {
        registry.add("app.gateway-url", () -> "http://127.0.0.1:" + gateway.getAddress().getPort());
    }

    @BeforeEach void setup() {
        client = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        failurePath=""; failureStatus=0; ticketStatus="OPEN"; guideStatus="DRAFT";
        historyActor=LEARNER;
        calls.clear(); lastBody=""; lastAuthorization=""; lastQuery="";
    }
    @AfterAll static void stop() { gateway.stop(0); }

    @ParameterizedTest @ValueSource(strings={"/login","/register","/guides","/guides/"+GUIDE,"/privacy","/accessibility","/legal"})
    void publicPagesRenderWithoutLogin(String path) throws Exception {
        var response=get(path); assertEquals(200,response.statusCode(),response.body());
        assertTrue(response.body().contains("CampusDesk")); assertFalse(response.body().contains("learner-test-token"));
        assertTrue(response.body().contains("Privacy (RGPD)"));
        assertTrue(response.body().contains("Accessibility: non-compliant"));
        assertTrue(response.body().contains("tabindex=\"-1\""));
    }

    @ParameterizedTest @ValueSource(strings={"/tickets","/tickets/new","/tickets/"+TICKET,"/profile","/manage/guides"})
    void protectedPagesRedirectAnonymousUsers(String path) throws Exception {
        var response=get(path); assertEquals(302,response.statusCode());
        assertTrue(response.headers().firstValue("location").orElse("").endsWith("/login"));
    }

    @Test void loginRotatesSessionAndCsrfWithoutExposingJwt() throws Exception {
        var before=get("/login"); String csrfBefore=csrf(before.body());
        var result=post("/login",Map.of("email","sam@example.test","password","CampusDesk2026!","_csrf",csrfBefore));
        assertEquals(302,result.statusCode(),result.body()); assertEquals("/tickets",relativeLocation(result));
        assertTrue(result.headers().allValues("set-cookie").stream().anyMatch(c->c.contains("HttpOnly") && c.contains("SameSite=Lax")));
        var page=get("/tickets");assertEquals(200,page.statusCode(),page.body());
        assertFalse(page.body().contains("learner-test-token"));assertNotEquals(csrfBefore,csrf(page.body()));
        assertTrue(lastAuthorization.equals("Bearer learner-test-token"));
    }

    @Test void loginFailureIsGenericAndDoesNotRedisplayPassword() throws Exception {
        String csrf=csrf(get("/login").body());
        var result=post("/login",Map.of("email","bad@example.test","password","MyWrongPassword!","_csrf",csrf));
        assertEquals(200,result.statusCode(),result.body());
        assertTrue(result.body().contains("The email address or password is incorrect."));
        assertFalse(result.body().contains("MyWrongPassword!"));
    }

    @Test void csrfProtectsLoginAndTicketMutations() throws Exception {
        assertEquals(403,post("/login",Map.of("email","sam@example.test","password","CampusDesk2026!")).statusCode());
        login(false);calls.clear();
        assertEquals(403,post("/tickets",Map.of("title","Issue","description","Problem","category","NETWORK")).statusCode());
        assertTrue(calls.isEmpty());
    }

    @Test void learnerCreatesAndEditsTicketUsingExactApiBodies() throws Exception {
        login(false);
        var form=get("/tickets/new");
        var result=post("/tickets",Map.of("title","Cannot connect","description","Tried restarting","category","NETWORK","version","","_csrf",csrf(form.body())));
        assertEquals(302,result.statusCode(),result.body());
        assertFalse(mapper.readTree(lastBody).has("version"));assertFalse(mapper.readTree(lastBody).has("submittedBy"));
        form=get("/tickets/"+TICKET+"/edit");assertEquals(200,form.statusCode(),form.body());
        result=post("/tickets/"+TICKET+"/edit",Map.of("title","Updated title","description","Still broken","category","NETWORK","version","0","_csrf",csrf(form.body())));
        assertEquals(302,result.statusCode(),result.body());assertEquals(0,mapper.readTree(lastBody).get("version").asInt());
    }

    @Test void invalidTicketStaysInFormAndDoesNotCallGateway() throws Exception {
        login(false);String csrf=csrf(get("/tickets/new").body());calls.clear();
        var result=post("/tickets",Map.of("title"," ","description","Problem","category","NETWORK","_csrf",csrf));
        assertEquals(200,result.statusCode(),result.body());assertTrue(result.body().contains("Check the highlighted fields"));
        assertTrue(calls.isEmpty());
    }

    @Test void ticketDetailUsesFeignSuggestionEndpointAndEscapesContent() throws Exception {
        login(false);var page=get("/tickets/"+TICKET);
        assertEquals(200,page.statusCode(),page.body());assertTrue(page.body().contains("Related guides"));
        assertTrue(calls.contains("GET /api/v1/tickets/"+TICKET+"/suggestions"));
        assertTrue(page.body().contains("&lt;script&gt;unsafe&lt;/script&gt;"));
        assertFalse(page.body().contains("<script>unsafe</script>"));
    }

    @Test void optionalSuggestionFailureDoesNotHideTicket() throws Exception {
        login(false);failurePath="/suggestions";failureStatus=503;
        var response=get("/tickets/"+TICKET);assertEquals(200,response.statusCode(),response.body());
        assertTrue(response.body().contains("You can still manage this ticket"));
    }

    @Test void supportSeesRequesterNameInTicketList() throws Exception {
        login(true); calls.clear();
        var page=get("/tickets");
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(text(page.body()).contains("Requester: Sam Taylor"));
        assertFalse(page.body().contains("Requester: "+LEARNER));
        assertEquals(1,calls.stream().filter(c->c.equals("GET /api/v1/auth/users/"+LEARNER)).count());
        assertEquals("Bearer support-test-token",lastAuthorization);
    }

    @Test void detailResolvesRequesterAssignedAgentAndSeparateHistoryActor() throws Exception {
        login(true); ticketStatus="IN_PROGRESS"; historyActor=OTHER_SUPPORT;
        var page=get("/tickets/"+TICKET);
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(text(page.body()).contains("Requester: Sam Taylor"));
        assertTrue(text(page.body()).contains("Assigned agent: Alex Taylor"));
        assertTrue(page.body().contains("Emma Support"));
        assertFalse(page.body().contains("User 11111111"));
        assertTrue(calls.contains("GET /api/v1/auth/users/"+OTHER_SUPPORT));
    }

    @Test void learnerSeesAssignedSupportName() throws Exception {
        login(false); ticketStatus="IN_PROGRESS"; historyActor=SUPPORT; calls.clear();
        var page=get("/tickets/"+TICKET);
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(text(page.body()).contains("Assigned agent: Alex Taylor"));
        assertEquals(1,calls.stream().filter(c->c.equals("GET /api/v1/auth/users/"+SUPPORT)).count());
        assertFalse(calls.contains("GET /api/v1/auth/users/"+LEARNER));
    }

    @ParameterizedTest @ValueSource(ints={403,404,503})
    void nameLookupFailureDoesNotHideTicketOrList(int status) throws Exception {
        login(true); failurePath="/api/v1/auth/users/"; failureStatus=status;
        var detail=get("/tickets/"+TICKET);
        assertEquals(200,detail.statusCode(),detail.body());
        assertTrue(text(detail.body()).contains("Requester: User 11111111"));
        var list=get("/tickets");
        assertEquals(200,list.statusCode(),list.body());
        assertTrue(text(list.body()).contains("Requester: User 11111111"));
    }

    @Test void unauthorizedNameLookupRedirectsToLogin() throws Exception {
        login(true); failurePath="/api/v1/auth/users/"; failureStatus=401;
        var response=get("/tickets/"+TICKET);
        assertEquals(302,response.statusCode(),response.body());
        assertTrue(relativeLocation(response).startsWith("/login"));
    }

    @Test void ticketOutageLeavesPublicGuidesAvailable() throws Exception {
        login(false);failurePath="/api/v1/tickets";failureStatus=503;
        var response=get("/tickets");assertEquals(503,response.statusCode());
        assertTrue(response.body().contains("Tickets are temporarily unavailable"));
        assertEquals(200,get("/guides").statusCode());
    }

    @Test void knowledgeOutageLeavesTicketListAvailable() throws Exception {
        login(false);failurePath="/api/v1/guides";failureStatus=503;
        assertEquals(503,get("/guides").statusCode());assertEquals(200,get("/tickets").statusCode());
    }

    @Test void authorizationFailureNeverRendersPrivateTicket() throws Exception {
        login(false);failurePath="/api/v1/tickets/"+TICKET;failureStatus=403;
        var response=get("/tickets/"+TICKET);assertEquals(403,response.statusCode());
        assertFalse(response.body().contains("Cannot connect"));
    }

    @Test void expiredBackendTokenClearsFrontendSession() throws Exception {
        login(false);failurePath="/api/v1/tickets";failureStatus=401;
        var response=get("/tickets");assertEquals(302,response.statusCode());
        assertEquals("/login?expired",relativeLocation(response));
        failureStatus=0;assertEquals(302,get("/profile").statusCode());
    }

    @Test void localExpiryPreventsBackendMutation() throws Exception {
        String csrf=csrf(get("/login").body());
        assertEquals(302,post("/login",Map.of("email","expired@example.test","password","CampusDesk2026!","_csrf",csrf)).statusCode());
        calls.clear();var response=get("/tickets");assertEquals(302,response.statusCode());
        assertEquals("/login?expired",relativeLocation(response));assertTrue(calls.isEmpty());
    }

    @Test void learnerCannotEnterSupportPagesOrActions() throws Exception {
        login(false);String csrf=csrf(get("/tickets").body());
        assertEquals(403,get("/manage/guides").statusCode());
        assertEquals(403,get("/tickets/"+TICKET+"/resolve").statusCode());
        assertEquals(403,post("/tickets/"+TICKET+"/take",Map.of("version","0","_csrf",csrf)).statusCode());
    }

    @Test void supportCannotCreateLearnerTickets() throws Exception {
        login(true);String csrf=csrf(get("/tickets").body());
        assertEquals(403,get("/tickets/new").statusCode());
        // Backend also enforces role on POST /tickets; the frontend restricts it as well.
        assertEquals(403,post("/tickets",Map.of("title","Issue","description","Help","category","NETWORK","_csrf",csrf)).statusCode());
    }

    @Test void supportTakesAndResolvesTicket() throws Exception {
        login(true);String csrf=csrf(get("/tickets/"+TICKET).body());
        assertEquals(302,post("/tickets/"+TICKET+"/take",Map.of("version","0","_csrf",csrf)).statusCode());
        ticketStatus="IN_PROGRESS";
        var response=get("/tickets/"+TICKET+"/resolve");assertEquals(200,response.statusCode(),response.body());
        assertTrue(response.body().contains("Resolution *"));assertTrue(response.body().contains("Related guides"));
        response=post("/tickets/"+TICKET+"/resolve",Map.of("version","0","resolution","Network reconfigured","_csrf",csrf(response.body())));
        assertEquals(302,response.statusCode(),response.body());assertTrue(lastBody.contains("Network reconfigured"));
        ticketStatus="RESOLVED";assertTrue(get("/tickets/"+TICKET).body().contains("Network reconfigured"));
    }

    @Test void resolvedTicketDoesNotOfferEditOrDelete() throws Exception {
        login(false);ticketStatus="RESOLVED";var result=get("/tickets/"+TICKET);
        assertEquals(200,result.statusCode(),result.body());assertFalse(result.body().contains("Delete ticket"));
        assertEquals(409,get("/tickets/"+TICKET+"/edit").statusCode());
    }

    @Test void resolvedTicketUsesGreenResolutionPanel() throws Exception {
        login(false);ticketStatus="RESOLVED";
        var page=get("/tickets/"+TICKET);
        assertEquals(200,page.statusCode(),page.body());
        var panel=Pattern.compile("<div class=\"resolution-panel\">([\\s\\S]*?)</div>").matcher(page.body());
        assertTrue(panel.find(),page.body());
        assertTrue(panel.group(1).contains("Network reconfigured"));
        assertTrue(panel.group(1).contains("resolution-heading"));
        var css=get("/css/app.css");assertEquals(200,css.statusCode());
        assertTrue(Pattern.compile("\\.resolution-panel\\s*\\{[^}]*background:\\s*#dcfce7",Pattern.DOTALL)
                .matcher(css.body()).find());
    }

    @Test void ticketSearchKeepsQueryAndFiltersWithoutSearchButton() throws Exception {
        login(false);
        var page=get("/tickets?q=Wi-Fi%20%26%20access&status=OPEN&category=NETWORK");
        assertEquals(200,page.statusCode(),page.body());
        assertFalse(page.body().contains("search-button"));
        assertFalse(page.body().contains("aria-label=\"Search tickets\""));
        assertTrue(page.body().contains("type=\"search\""));
        assertTrue(page.body().contains("Press Enter to search"));
        String query=URLDecoder.decode(lastQuery,StandardCharsets.UTF_8);
        assertTrue(query.contains("q=Wi-Fi & access"),query);
        assertTrue(query.contains("status=OPEN"),query);
        assertTrue(query.contains("category=NETWORK"),query);
    }

    @Test void privacyAndAccessibilityPagesDescribeActualScopeAndContact() throws Exception {
        var privacy=get("/privacy");assertEquals(200,privacy.statusCode());
        assertTrue(privacy.body().contains("CampusDesk test owner"));
        assertTrue(privacy.body().contains("mailto:project-owner@example.test"));
        assertTrue(privacy.body().contains("No automatic retention or account-erasure workflow is claimed"));
        var accessibility=get("/accessibility");assertEquals(200,accessibility.statusCode());
        assertTrue(accessibility.body().contains("has not undergone a complete RGAA audit"));
        assertTrue(accessibility.body().contains("Automated application tests do not establish RGAA conformity"));
    }

    @Test void registrationErrorsAreAssociatedWithInputs() throws Exception {
        String csrf=csrf(get("/register").body());
        var page=post("/register",Map.of("firstName"," ","lastName","Taylor","email","sam@example.test",
                "password","short","_csrf",csrf));
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(page.body().contains("id=\"firstName-error\""));
        assertTrue(page.body().contains("aria-describedby=\"firstName-error\""));
        assertTrue(page.body().contains("aria-describedby=\"password-help password-error\""));
        assertTrue(page.body().contains("aria-invalid=\"true\""));
        assertFalse(page.body().contains("value=\"short\""));
    }

    @Test void ticketFormIncludesPrivacyGuidanceAndAssociatedErrors() throws Exception {
        login(false);var form=get("/tickets/new");
        assertTrue(form.body().contains("Never include passwords, health or bank information"));
        assertTrue(form.body().contains("aria-describedby=\"ticket-privacy\""));
        var page=post("/tickets",Map.of("title"," ","description"," ","category","NETWORK","_csrf",csrf(form.body())));
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(page.body().contains("aria-describedby=\"title-error\""));
        assertTrue(page.body().contains("aria-describedby=\"ticket-privacy description-error\""));
    }

    @Test void guideStepErrorsHaveAssociatedLabelsAndMessages() throws Exception {
        login(true);var form=get("/manage/guides/new");
        var fields=guideForm(csrf(form.body()));
        fields.put("steps[0].title"," ");fields.put("steps[0].instructions"," ");
        var page=post("/manage/guides",fields);
        assertEquals(200,page.statusCode(),page.body());
        assertTrue(page.body().contains("id=\"step-title-error-0\""));
        assertTrue(page.body().contains("aria-describedby=\"step-title-error-0\""));
        assertTrue(page.body().contains("aria-describedby=\"step-instructions-error-0\""));
    }

    @Test void conflictsPreserveUnsavedTicketValues() throws Exception {
        login(false);String csrf=csrf(get("/tickets/"+TICKET+"/edit").body());
        failurePath="/api/v1/tickets/"+TICKET;failureStatus=409;
        var result=post("/tickets/"+TICKET+"/edit",Map.of("title","My unsaved title","description","Keep this text","category","NETWORK","version","0","_csrf",csrf));
        assertEquals(200,result.statusCode(),result.body());assertTrue(result.body().contains("My unsaved title"));
        assertTrue(result.body().contains("Your changes have not been saved"));
    }

    @Test void registrationCreatesAccountAndShowsSuccessScreen() throws Exception {
        String csrf=csrf(get("/register").body());
        var result=post("/register",Map.of("firstName","Sam","lastName","Taylor","email","sam@example.test","password","CampusDesk2026!","_csrf",csrf));
        assertEquals(302,result.statusCode(),result.body());
        assertEquals("/register/success",relativeLocation(result));
        assertTrue(get("/register/success").body().contains("You’re ready to go"));
        assertFalse(lastBody.contains("role"));
    }

    @Test void profileReadsAndUpdatesOnlyNames() throws Exception {
        login(false);var form=get("/profile");assertEquals(200,form.statusCode(),form.body());
        var result=post("/profile",Map.of("firstName","Samuel","lastName","Green","_csrf",csrf(form.body())));
        assertEquals(302,result.statusCode(),result.body());var body=mapper.readTree(lastBody);
        assertEquals(2,body.size());assertEquals("Samuel",body.get("firstName").asString());
    }

    @Test void supportGuideEditorCreatesStrictApiBodyWithOrderedSteps() throws Exception {
        login(true);var form=get("/manage/guides/new");assertEquals(200,form.statusCode(),form.body());
        Map<String,String> fields=guideForm(csrf(form.body()));
        fields.put("steps[1].title","Reconnect");fields.put("steps[1].instructions","Select the network");
        var result=post("/manage/guides",fields);assertEquals(302,result.statusCode(),result.body());
        var body=mapper.readTree(lastBody);assertFalse(body.has("version"));
        assertEquals(2,body.get("steps").size());assertEquals(2,body.get("steps").get(0).size());
        assertEquals("Reconnect",body.get("steps").get(1).get("title").asString());
        assertEquals("/manage/guides/"+GUIDE,relativeLocation(result));
    }

    @Test void supportCanEditPublishUnpublishAndDeleteDraft() throws Exception {
        login(true);var form=get("/manage/guides/"+GUIDE+"/edit");assertEquals(200,form.statusCode(),form.body());
        var fields=guideForm(csrf(form.body()));fields.put("version","0");
        assertEquals(302,post("/manage/guides/"+GUIDE+"/edit",fields).statusCode());
        assertEquals(0,mapper.readTree(lastBody).get("version").asInt());
        for(String action:List.of("publish","unpublish","delete")) {
            var page=get("/manage/guides/"+GUIDE);
            assertEquals(302,post("/manage/guides/"+GUIDE+"/"+action,Map.of("version","0","_csrf",csrf(page.body()))).statusCode());
        }
    }

    @Test void publishedGuideRequiresUnpublishAndPublicReadDoesNotUseJwt() throws Exception {
        login(true);guideStatus="PUBLISHED";
        var page=get("/manage/guides/"+GUIDE);assertEquals(200,page.statusCode(),page.body());
        assertTrue(page.body().contains("Unpublish before editing"));
        assertEquals(302,get("/manage/guides/"+GUIDE+"/edit").statusCode());
        assertEquals(200,get("/guides/"+GUIDE).statusCode());assertEquals("",lastAuthorization);
    }

    @Test void publicationStatusAndSearchAreForwardedAndEncodedOnce() throws Exception {
        login(true);assertEquals(200,get("/manage/guides?q=Wi%20Fi%2B&status=DRAFT&category=NETWORK").statusCode());
        assertTrue(lastQuery.contains("status=DRAFT"));assertTrue(lastQuery.contains("q=Wi%20Fi%2B"),lastQuery);
        assertEquals(200,get("/guides").statusCode());assertTrue(lastQuery.contains("status=PUBLISHED"));
    }

    @Test void invalidFiltersAndMissingRecordsRenderSafeErrors() throws Exception {
        login(false);assertEquals(400,get("/tickets?category=INVALID").statusCode());
        assertEquals(400,get("/tickets?page=-1").statusCode());
        assertEquals(404,get("/does-not-exist").statusCode());
    }

    @Test void logoutRequiresPostAndInvalidatesSession() throws Exception {
        login(false);String csrf=csrf(get("/tickets").body());
        assertEquals(302,post("/logout",Map.of("_csrf",csrf)).statusCode());
        assertEquals(302,get("/tickets").statusCode());
    }

    String text(String html) {
        return html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").strip();
    }

    HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).GET().build(),HttpResponse.BodyHandlers.ofString());
    }
    HttpResponse<String> post(String path,Map<String,String> fields) throws Exception {
        String body=fields.entrySet().stream().map(e->URLEncoder.encode(e.getKey(),StandardCharsets.UTF_8)+"="+URLEncoder.encode(e.getValue(),StandardCharsets.UTF_8)).collect(java.util.stream.Collectors.joining("&"));
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    void login(boolean support) throws Exception {
        String csrf=csrf(get("/login").body());
        var response=post("/login",Map.of("email",support?"support@example.test":"sam@example.test","password","CampusDesk2026!","_csrf",csrf));
        assertEquals(302,response.statusCode(),response.body());
    }
    String relativeLocation(HttpResponse<String> response) {
        URI location=URI.create(response.headers().firstValue("location").orElseThrow());
        return location.getRawPath() + (location.getRawQuery()==null ? "" : "?"+location.getRawQuery());
    }
    String csrf(String html) {
        Matcher matcher=Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
        assertTrue(matcher.find(),html);return matcher.group(1);
    }
    Map<String,String> guideForm(String csrf) {
        Map<String,String> f=new HashMap<>();f.put("title","Reconnect Wi-Fi");f.put("summary","Network guide");f.put("category","NETWORK");
        f.put("steps[0].title","Settings");f.put("steps[0].instructions","Open settings");f.put("_csrf",csrf);return f;
    }

    static HttpServer startGateway() {
        try {
            var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/",exchange->{
                String path=exchange.getRequestURI().getPath();String method=exchange.getRequestMethod();
                calls.add(method+" "+path);lastQuery=Optional.ofNullable(exchange.getRequestURI().getRawQuery()).orElse("");
                lastAuthorization=Optional.ofNullable(exchange.getRequestHeaders().getFirst("Authorization")).orElse("");
                String body=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
                if(!body.isBlank())lastBody=body;
                int status=200;String response="{}";boolean support=lastAuthorization.contains("support-test-token");
                if(failureStatus!=0 && path.contains(failurePath)){status=failureStatus;response="{\"message\":\"Backend error\"}";}
                else if(path.endsWith("/auth/login")) {
                    boolean isSupport=body.contains("support@");String role=isSupport?"SUPPORT":"LEARNER";
                    if(body.contains("bad@")){status=401;response="{\"message\":\"Invalid credentials\"}";}
                    else response="{\"accessToken\":\""+(isSupport?"support-test-token":"learner-test-token")+"\",\"tokenType\":\"Bearer\",\"expiresIn\":"+(body.contains("expired@")?-1:900)+",\"user\":"+user(isSupport)+"}";
                } else if(path.endsWith("/auth/register")){status=201;response=user(false);}
                else if(path.endsWith("/auth/me"))response=user(support);
                else if(path.startsWith("/api/v1/auth/users/")) {
                    String id=path.substring(path.lastIndexOf('/')+1);
                    String first=id.equals(SUPPORT)?"Alex":id.equals(OTHER_SUPPORT)?"Emma":"Sam";
                    String last=id.equals(OTHER_SUPPORT)?"Support":"Taylor";
                    response="{\"id\":\""+id+"\",\"firstName\":\""+first+"\",\"lastName\":\""+last+"\"}";
                }
                else if(path.endsWith("/suggestions"))response="["+guide()+"]";
                else if(path.endsWith("/history"))response="[{\"id\":\""+GUIDE+"\",\"performedBy\":\""+historyActor+"\",\"occurredAt\":\""+NOW+"\",\"previousStatus\":null,\"newStatus\":\"OPEN\"}]";
                else if(path.equals("/api/v1/tickets")){
                    if(method.equals("POST")){status=support?403:201;response=ticket();}
                    else response=page(ticket());
                } else if(path.startsWith("/api/v1/tickets/"))response=ticket();
                else if(path.equals("/api/v1/guides")){
                    if(method.equals("POST")){status=201;response=guide();} else response=page(guide());
                } else if(path.startsWith("/api/v1/guides/"))response=guide();
                else {status=404;response="{\"message\":\"Not found\"}";}
                byte[] bytes=response.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
            });server.start();return server;
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    static String user(boolean support) {
        return "{\"id\":\""+(support?SUPPORT:LEARNER)+"\",\"firstName\":\""+(support?"Alex":"Sam")+"\",\"lastName\":\"Taylor\",\"email\":\"sam@example.test\",\"role\":\""+(support?"SUPPORT":"LEARNER")+"\"}";
    }
    static String ticket() {
        return "{\"id\":\""+TICKET+"\",\"submittedBy\":\""+LEARNER+"\",\"assignedTo\":"+(ticketStatus.equals("OPEN")?"null":"\""+SUPPORT+"\"")+",\"title\":\"Cannot connect\",\"description\":\"<script>unsafe</script>\",\"category\":\"NETWORK\",\"status\":\""+ticketStatus+"\",\"createdAt\":\""+NOW+"\",\"updatedAt\":\""+NOW+"\",\"resolution\":\"Network reconfigured\",\"resolvedAt\":\""+NOW+"\",\"version\":0}";
    }
    static String guide() {
        return "{\"id\":\""+GUIDE+"\",\"authorId\":\""+SUPPORT+"\",\"title\":\"Reconnect Wi-Fi\",\"summary\":\"Network guide\",\"category\":\"NETWORK\",\"status\":\""+guideStatus+"\",\"steps\":[{\"position\":1,\"title\":\"Settings\",\"instructions\":\"Open settings\"}],\"version\":0,\"createdAt\":\"2026-10-10T09:10:00Z\",\"updatedAt\":\"2026-10-10T09:10:00Z\"}";
    }
    static String page(String content){return "{\"content\":["+content+"],\"page\":0,\"size\":10,\"totalElements\":1,\"totalPages\":1}";}
}
