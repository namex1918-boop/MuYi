package com.mark.screenlingo;

import com.google.protobuf.CodedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Reads only the small MediaPipe LlmParameters protobuf, never model weights. */
final class BenchCapacity {
    static final int INPUT_LIMIT = 512;
    // MediaPipe 0.10.27 exposes sizeInTokens for the prompt text, but not a public
    // API that returns the native role-template expansion. Keep a visible allowance
    // when a task's metadata cannot be decoded instead of rejecting the model.
    static final int FALLBACK_TEMPLATE_ALLOWANCE = 64;
    private static final int METADATA_LIMIT = 128 * 1024;
    private static final int METADATA_MARKER_LIMIT = 512;
    // Include the BOS token and padding for the native template/tokenizer boundary.
    private static final int RESERVE = 16;

    private final List<String> before;
    private final List<String> after;

    private BenchCapacity(List<String> before, List<String> after) {
        this.before = before;
        this.after = after;
    }

    static BenchCapacity read(File file) throws IOException {
        try (ZipFile archive = new ZipFile(file)) {
            ZipEntry metadata = null;
            int matches = 0;
            var entries = archive.entries();
            while (entries.hasMoreElements()) {
                ZipEntry candidate = entries.nextElement();
                String name = candidate.getName();
                if (name.equalsIgnoreCase("METADATA") || name.toUpperCase(java.util.Locale.ROOT).endsWith("/METADATA")) {
                    metadata = candidate;
                    matches++;
                }
            }
            if (metadata == null || matches != 1 || metadata.isDirectory() || metadata.getSize() <= 0
                    || metadata.getSize() > METADATA_LIMIT) {
                throw unknown();
            }
            byte[] bytes = new byte[(int) metadata.getSize()];
            try (DataInputStream input = new DataInputStream(archive.getInputStream(metadata))) {
                input.readFully(bytes);
                if (input.read() != -1) throw unknown();
            }
            return parse(bytes);
        }
    }

    static BenchCapacity parse(byte[] metadata) throws IOException {
        if (metadata.length == 0 || metadata.length > METADATA_LIMIT) throw unknown();
        CodedInputStream in = CodedInputStream.newInstance(metadata);
        String user = "", model = "", end = "";
        boolean hasStart = false;
        List<String> before = new ArrayList<>();
        List<String> after = new ArrayList<>();
        for (int tag; (tag = in.readTag()) != 0;) {
            switch (tag) {
                case 32 -> hasStart = in.readInt32() >= 0; // LlmParameters.start_token_id
                case 50 -> hasStart = !marker(in).isEmpty(); // start_token
                case 66 -> appendTemplate(in.readByteArray(), before, after); // prompt_template
                case 90 -> user = marker(in); // user_role_token
                case 106 -> model = marker(in); // model_role_token
                case 114 -> end = marker(in); // end_role_token
                case 138 -> appendRoleTemplates(in.readByteArray(), before, after); // prompt_templates
                default -> {
                    // Known model/normalization fields do not install additional prompt roles.
                    int field = tag >>> 3;
                    if ((field != 1 && field != 2 && field != 3 && field != 5 && field != 7
                            && field != 9 && field != 12 && field != 16 && field != 18 && field != 19
                            && field != 20 && field != 21) || !in.skipField(tag)) throw unknown();
                }
            }
        }
        if (!hasStart) throw unknown();
        if (!user.isEmpty() || !model.isEmpty() || !end.isEmpty()) {
            if (user.isEmpty() || model.isEmpty() || end.isEmpty()) throw unknown();
            before.add(user + "\n");
            after.add(end + "\n");
            after.add(model + "\n");
        }
        if (before.isEmpty() && after.isEmpty()) throw unknown();
        return new BenchCapacity(Collections.unmodifiableList(before), Collections.unmodifiableList(after));
    }

    private static void appendRoleTemplates(byte[] bytes, List<String> before, List<String> after) throws IOException {
        CodedInputStream in = CodedInputStream.newInstance(bytes);
        for (int tag; (tag = in.readTag()) != 0;) {
            switch (tag) {
                case 10, 26 -> appendTemplate(in.readByteArray(), before, after); // user/system
                case 18 -> appendTemplate(in.readByteArray(), after, after); // model
                default -> throw unknown();
            }
        }
    }

    private static void appendTemplate(byte[] bytes, List<String> before, List<String> after) throws IOException {
        CodedInputStream in = CodedInputStream.newInstance(bytes);
        for (int tag; (tag = in.readTag()) != 0;) {
            List<String> destination = switch (tag) {
                case 10, 18 -> before; // session_prefix / prompt_prefix
                case 26 -> after; // prompt_suffix
                default -> throw unknown();
            };
            String text = marker(in);
            if (!text.isEmpty()) destination.add(text);
        }
    }

    private static String marker(CodedInputStream in) throws IOException {
        String text = in.readStringRequireUtf8();
        if (text.length() > METADATA_MARKER_LIMIT) throw unknown();
        return text;
    }

    int inputUpperEstimate(String prompt, ToIntFunction<String> tokens) throws IOException {
        int promptTokens = tokens.applyAsInt(prompt);
        if (promptTokens <= 0) throw unknown();
        long total = promptTokens;
        StringBuilder wrapped = new StringBuilder();
        for (String prefix : before) {
            wrapped.append(prefix);
            total += markerTokens(prefix, tokens);
        }
        wrapped.append(prompt);
        for (String suffix : after) {
            wrapped.append(suffix);
            total += markerTokens(suffix, tokens);
        }
        int joined = tokens.applyAsInt(wrapped.toString());
        if (joined <= 0) throw unknown();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(joined, total) + RESERVE);
    }

    static int conservativeInputUpperEstimate(String prompt, ToIntFunction<String> tokens) throws IOException {
        int promptTokens = tokens.applyAsInt(prompt);
        if (promptTokens <= 0) throw unknown();
        long estimate = (long) promptTokens + FALLBACK_TEMPLATE_ALLOWANCE + RESERVE;
        return (int) Math.min(Integer.MAX_VALUE, estimate);
    }

    private static int markerTokens(String value, ToIntFunction<String> tokens) throws IOException {
        int count = tokens.applyAsInt(value);
        if (count < 0) throw unknown();
        return count;
    }

    private static IOException unknown() {
        return new IOException("无法确认模型模板的完整输入容量。");
    }
}
