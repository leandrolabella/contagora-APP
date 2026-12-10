package br.com.devleo.partecerta;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.http.Cookie;

/**
 * Um navegador nos testes: guarda os cookies SESSION e XSRF-TOKEN e devolve o token no header X-XSRF-TOKEN
 * nas escritas, exatamente como o frontend vai fazer. (Não usamos o csrf() do spring-security-test porque
 * ele troca o repositório de CSRF do contexto compartilhado e esconde problemas do fluxo real.)
 */
public final class ApiClient {

    public static final String PASSWORD = "senha-de-teste-123";

    private final MockMvc mvc;
    private Cookie session;
    private Cookie xsrf;
    private String email;

    private ApiClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Navegador sem login, já com o cookie XSRF-TOKEN (o frontend chama GET /auth/csrf ao abrir). */
    public static ApiClient anonymous(MockMvc mvc) throws Exception {
        ApiClient client = new ApiClient(mvc);
        client.get("/api/v1/auth/csrf").andExpect(status().isOk());
        return client;
    }

    /** Cadastra um usuário novo (e-mail único) e devolve o navegador já logado. */
    public static ApiClient register(MockMvc mvc, String name) throws Exception {
        ApiClient client = anonymous(mvc);
        String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        client.register(name, email, PASSWORD).andExpect(status().isCreated());
        return client;
    }

    public ResultActions register(String name, String email, String password) throws Exception {
        this.email = email;
        return post("/api/v1/auth/register",
                "{\"name\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(name, email, password));
    }

    public ResultActions login(String email, String password) throws Exception {
        this.email = email;
        return post("/api/v1/auth/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    /** Login com "lembrar de mim" marcado. */
    public ResultActions loginRemembered(String email, String password) throws Exception {
        this.email = email;
        return post("/api/v1/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\",\"remember\":true}".formatted(email, password));
    }

    public ResultActions get(String url) throws Exception {
        return perform(MockMvcRequestBuilders.get(url), false);
    }

    public ResultActions post(String url, String json) throws Exception {
        return perform(MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(json), true);
    }

    public ResultActions postWithoutCsrf(String url, String json) throws Exception {
        return perform(MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(json), false);
    }

    public ResultActions put(String url, String json) throws Exception {
        return perform(MockMvcRequestBuilders.put(url).contentType(MediaType.APPLICATION_JSON).content(json), true);
    }

    /** PUT multipart com o arquivo no campo "file", como o input type=file do frontend manda. */
    public ResultActions upload(String url, String fileName, String contentType, byte[] content) throws Exception {
        return perform(MockMvcRequestBuilders.multipart(HttpMethod.PUT, url)
                .file(new MockMultipartFile("file", fileName, contentType, content)), true);
    }

    public ResultActions delete(String url) throws Exception {
        return perform(MockMvcRequestBuilders.delete(url), true);
    }

    public Cookie session() {
        return session;
    }

    public String email() {
        return email;
    }

    public static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> builder, boolean sendCsrf) throws Exception {
        if (session != null) {
            builder.cookie(session);
        }
        if (xsrf != null) {
            builder.cookie(xsrf);
            if (sendCsrf) {
                builder.header("X-XSRF-TOKEN", xsrf.getValue());
            }
        }
        ResultActions result = mvc.perform(builder);
        MockHttpServletResponse response = result.andReturn().getResponse();
        session = updated(session, last(response, "SESSION"));
        xsrf = updated(xsrf, last(response, "XSRF-TOKEN"));
        return result;
    }

    /** Uma resposta pode ter vários Set-Cookie com o mesmo nome (apaga o antigo, grava o novo): vale o último. */
    private static Cookie last(MockHttpServletResponse response, String name) {
        Cookie found = null;
        for (Cookie c : response.getCookies()) {
            if (c.getName().equals(name)) {
                found = c;
            }
        }
        return found;
    }

    /** Aplica o Set-Cookie da resposta: valor novo substitui; Max-Age=0 apaga. */
    private static Cookie updated(Cookie current, Cookie fromResponse) {
        if (fromResponse == null) {
            return current;
        }
        return fromResponse.getMaxAge() == 0 || fromResponse.getValue().isEmpty() ? null : fromResponse;
    }
}
