package com.example.cloud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

class FileTest extends IntegrationTest {

    @Test
    void uploadListDownloadDelete() throws Exception {
        MockHttpSession user = newUser();
        String id = idOf(upload(user, "Été notes.txt", 300).andExpect(status().isCreated()));

        mvc.perform(get("/api/files").session(user))
                .andExpect(jsonPath("$.files[0].name").value("Été notes.txt"))
                .andExpect(jsonPath("$.totalFiles").value(1))
                .andExpect(jsonPath("$.usedBytes").value(300));
        mvc.perform(get("/api/files/{id}/content", id).session(user))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("attachment")))
                .andExpect(header().string("Content-Disposition", containsString("%C3%89t%C3%A9%20notes.txt")))
                .andExpect(content().bytes(new byte[300]));

        long before = filesOnDisk();
        mvc.perform(delete("/api/files/{id}", id).session(user).with(csrf())).andExpect(status().isNoContent());
        assertThat(filesOnDisk()).isEqualTo(before - 1);
        mvc.perform(delete("/api/files/{id}", id).session(user).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/files").session(user)).andExpect(jsonPath("$.usedBytes").value(0));
    }

    @Test
    void oneUserCannotReachAnotherUsersFile() throws Exception {
        MockHttpSession owner = newUser();
        MockHttpSession other = newUser();
        String id = idOf(upload(owner, "private.txt", 10));

        mvc.perform(get("/api/files").session(other)).andExpect(jsonPath("$.totalFiles").value(0));
        mvc.perform(get("/api/files/{id}/content", id).session(other)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/files/{id}", id).session(other).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/{id}/content", id)).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/files/{id}/content", id).session(owner)).andExpect(status().isOk());
    }

    @Test
    void parallelUploadsCannotPassTheQuota() throws Exception {
        MockHttpSession user = newUser();
        long before = filesOnDisk();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Callable<Integer>> uploads = IntStream.range(0, 8)
                    .<Callable<Integer>>mapToObj(i -> () -> upload(user, "f" + i, 400).andReturn().getResponse()
                            .getStatus())
                    .toList();
            List<Integer> results = pool.invokeAll(uploads).stream().map(f -> f.resultNow()).toList();
            assertThat(results).filteredOn(s -> s == 201).hasSize(2);
            assertThat(results).filteredOn(s -> s == 413).hasSize(6);
        }
        assertThat(filesOnDisk()).as("rejected uploads leave nothing behind").isEqualTo(before + 2);
        mvc.perform(get("/api/files").session(user)).andExpect(jsonPath("$.usedBytes").value(800));
    }

    @Test
    void fileNamesNeverBecomePaths() throws Exception {
        MockHttpSession user = newUser();
        upload(user, "../../etc/passwd", 1).andExpect(jsonPath("$.name").value("passwd"));
        upload(user, "folder/", 1).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsBadPaging() throws Exception {
        MockHttpSession user = newUser();
        mvc.perform(get("/api/files?size=101").session(user)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/files?page=-1").session(user)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/files/not-an-id/content").session(user)).andExpect(status().isBadRequest());
    }

    private ResultActions upload(MockHttpSession session, String name, int size) throws Exception {
        return mvc.perform(multipart("/api/files")
                .file(new MockMultipartFile("file", name, "text/plain", new byte[size]))
                .session(session).with(csrf()));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private static long filesOnDisk() throws Exception {
        try (var files = Files.list(storage)) {
            return files.count();
        }
    }
}
