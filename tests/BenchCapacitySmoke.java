package com.mark.screenlingo;

import com.google.protobuf.CodedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Synthetic MediaPipe metadata exercises supported templates and fail-closed cases. */
public final class BenchCapacitySmoke {
    private BenchCapacitySmoke() {}

    interface WriteFields { void write(CodedOutputStream out) throws IOException; }

    static byte[] proto(WriteFields contents) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        CodedOutputStream out = CodedOutputStream.newInstance(bytes);
        contents.write(out);
        out.flush();
        return bytes.toByteArray();
    }

    static void require(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    static void reject(byte[] metadata) throws IOException {
        try {
            BenchCapacity.parse(metadata);
            throw new AssertionError("Unknown template was accepted");
        } catch (IOException expected) {
            // An archive without a known full template cannot be scored.
        }
    }

    public static void main(String[] args) throws Exception {
        byte[] legacy = proto(out -> {
            out.writeInt32(4, 2);
            out.writeByteArray(8, proto(template -> {
                template.writeString(2, "user:");
                template.writeString(3, "model:");
            }));
        });
        BenchCapacity measured = BenchCapacity.parse(legacy);
        require(measured.inputUpperEstimate("a".repeat(485), String::length) == BenchCapacity.INPUT_LIMIT);
        require(measured.inputUpperEstimate("a".repeat(486), String::length) > BenchCapacity.INPUT_LIMIT);
        require(measured.inputUpperEstimate("abc", text -> text.length() > 10 ? 30 : 1) == 46);

        byte[] roles = proto(out -> {
            out.writeString(6, "<bos>");
            out.writeString(11, "<start_of_turn>user");
            out.writeString(13, "<start_of_turn>model");
            out.writeString(14, "<end_of_turn>");
        });
        require(BenchCapacity.parse(roles).inputUpperEstimate("abc", String::length) > 55);
        byte[] withChannels = proto(out -> {
            out.writeInt32(4, 2);
            out.writeString(19, "thinking");
            out.writeByteArray(8, proto(template -> template.writeString(2, "user:")));
        });
        require(BenchCapacity.parse(withChannels).inputUpperEstimate("abc", String::length) > 0);

        byte[] templates = proto(out -> {
            out.writeInt32(4, 2);
            out.writeByteArray(17, proto(group -> {
                group.writeByteArray(1, proto(template -> template.writeString(2, "user:")));
                group.writeByteArray(2, proto(template -> template.writeString(2, "assistant:")));
            }));
        });
        require(BenchCapacity.parse(templates).inputUpperEstimate("abc", String::length) == 34);
        require(BenchCapacity.conservativeInputUpperEstimate("abc", String::length)
                == 3 + BenchCapacity.FALLBACK_TEMPLATE_ALLOWANCE + 16);
        for (BenchQuestions.Question question : BenchQuestions.ALL) {
            int conservative = BenchCapacity.conservativeInputUpperEstimate(question.prompt,
                    text -> (text.codePointCount(0, text.length()) + 1) / 2);
            require(conservative <= BenchCapacity.INPUT_LIMIT);
        }
        reject(proto(out -> out.writeInt32(4, 2)));
        reject(proto(out -> out.writeByteArray(8, proto(template -> template.writeString(2, "user:")))));
        reject(proto(out -> { out.writeInt32(4, 2); out.writeString(11, "user"); }));
        reject(proto(out -> { out.writeRawBytes(legacy); out.writeString(22, "unknown"); }));
    }
}
