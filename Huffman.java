import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;


public class Huffman {

    static class Node {
        final int symbol;      
        final long freq;       
        final int order;      
        final Node left, right;

        Node(int symbol, long freq, int order, Node left, Node right) {
            this.symbol = symbol;
            this.freq = freq;
            this.order = order;
            this.left = left;
            this.right = right;
        }

        boolean isLeaf() {
            return left == null && right == null;
        }
    }


    static Node buildTree(Map<Integer, Long> freq) {
        PriorityQueue<Node> pq = new PriorityQueue<>(
                Comparator.<Node>comparingLong(n -> n.freq).thenComparingInt(n -> n.order));
        int order = 0;
        for (Map.Entry<Integer, Long> e : new TreeMap<>(freq).entrySet()) {
            pq.add(new Node(e.getKey(), e.getValue(), order++, null, null));
        }
        while (pq.size() > 1) {
            Node a = pq.poll();
            Node b = pq.poll();
            pq.add(new Node(-1, a.freq + b.freq, order++, a, b));
        }
        return pq.poll();
    }

    static void buildCodes(Node n, String prefix, Map<Integer, String> codes) {
        if (n == null) return;
        if (n.isLeaf()) {
            codes.put(n.symbol, prefix.isEmpty() ? "0" : prefix); // випадок одного символа
            return;
        }
        buildCodes(n.left, prefix + "0", codes);
        buildCodes(n.right, prefix + "1", codes);
    }

    static void demo(String text) {
        if (text.isEmpty()) {
            System.out.println("Порожня фраза.");
            return;
        }
        Map<Integer, Long> freq = new HashMap<>();
        for (char c : text.toCharArray()) freq.merge((int) c, 1L, Long::sum);

        Node root = buildTree(freq);
        Map<Integer, String> codes = new HashMap<>();
        buildCodes(root, "", codes);

        int n = text.length();
        System.out.println("Фраза: \"" + text + "\" (" + n + " знаків, " + freq.size() + " унікальних)\n");
        System.out.printf("%-8s %-7s %-8s %s%n", "Символ", "К-сть", "Вага", "Код");

        List<Map.Entry<Integer, Long>> sorted = new ArrayList<>(freq.entrySet());
        sorted.sort((x, y) -> {
            int c = Long.compare(y.getValue(), x.getValue());
            return c != 0 ? c : Integer.compare(x.getKey(), y.getKey());
        });
        for (Map.Entry<Integer, Long> e : sorted) {
            char ch = (char) (int) e.getKey();
            String shown = ch == ' ' ? "' '" : String.valueOf(ch);
            System.out.printf("%-8s %-7d %-8.2f %s%n", shown, e.getValue(),
                    (double) e.getValue() / n, codes.get(e.getKey()));
        }

        StringBuilder encoded = new StringBuilder();
        for (char c : text.toCharArray()) encoded.append(codes.get((int) c));

        // Рівномірний код: ceil(log2(k)) біт на символ (мінімум 1)
        int k = freq.size();
        int bitsPerSymbol = Math.max(1, 32 - Integer.numberOfLeadingZeros(k - 1));
        long uniform = (long) bitsPerSymbol * n;

        System.out.println("\nЗакодована фраза: " + encoded);
        System.out.println("Довжина (Хаффман):     " + encoded.length() + " біт");
        System.out.println("Довжина (рівномірний): " + uniform + " біт (" + bitsPerSymbol + " біт/символ)");
        System.out.printf("Економія: %.1f%%%n", 100.0 * (uniform - encoded.length()) / uniform);

        System.out.println("Декодовано: " + decodeString(root, encoded.toString()));
    }

    static String decodeString(Node root, String bits) {
        StringBuilder sb = new StringBuilder();
        if (root.isLeaf()) {
            for (int i = 0; i < bits.length(); i++) sb.append((char) root.symbol);
            return sb.toString();
        }
        Node cur = root;
        for (int i = 0; i < bits.length(); i++) {
            cur = bits.charAt(i) == '0' ? cur.left : cur.right;
            if (cur.isLeaf()) {
                sb.append((char) cur.symbol);
                cur = root;
            }
        }
        return sb.toString();
    }


    static void compress(Path in, Path out) throws IOException {
        byte[] data = Files.readAllBytes(in);

        Map<Integer, Long> freq = new HashMap<>();
        for (byte b : data) freq.merge(b & 0xFF, 1L, Long::sum);

        try (DataOutputStream os = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(out)))) {
            os.writeLong(data.length);
            os.writeShort(freq.size());
            for (Map.Entry<Integer, Long> e : new TreeMap<>(freq).entrySet()) {
                os.writeByte(e.getKey());
                os.writeLong(e.getValue());
            }
            if (data.length > 0) {
                Node root = buildTree(freq);
                Map<Integer, String> codeMap = new HashMap<>();
                buildCodes(root, "", codeMap);
                String[] codes = new String[256];
                for (Map.Entry<Integer, String> e : codeMap.entrySet()) codes[e.getKey()] = e.getValue();

                int cur = 0, nbits = 0;
                for (byte b : data) {
                    for (char bit : codes[b & 0xFF].toCharArray()) {
                        cur = (cur << 1) | (bit - '0');
                        if (++nbits == 8) {
                            os.writeByte(cur);
                            cur = 0;
                            nbits = 0;
                        }
                    }
                }
                if (nbits > 0) os.writeByte(cur << (8 - nbits));
            }
        }
        long outSize = Files.size(out);
        System.out.printf("Стиснуто: %d -> %d байт (%.1f%% від оригіналу)%n",
                data.length, outSize, data.length == 0 ? 100.0 : 100.0 * outSize / data.length);
    }

    static void decompress(Path in, Path out) throws IOException {
        try (DataInputStream is = new DataInputStream(new BufferedInputStream(Files.newInputStream(in)))) {
            long length = is.readLong();
            int distinct = is.readUnsignedShort();
            Map<Integer, Long> freq = new HashMap<>();
            for (int i = 0; i < distinct; i++) {
                int sym = is.readUnsignedByte();
                freq.put(sym, is.readLong());
            }
            byte[] result = new byte[(int) length];
            if (length > 0) {
                Node root = buildTree(freq);
                if (root.isLeaf()) {
                    Arrays.fill(result, (byte) root.symbol);
                } else {
                    byte[] payload = is.readAllBytes();
                    Node cur = root;
                    int pos = 0;
                    outer:
                    for (byte b : payload) {
                        for (int i = 7; i >= 0; i--) {
                            cur = ((b >> i) & 1) == 0 ? cur.left : cur.right;
                            if (cur.isLeaf()) {
                                result[pos++] = (byte) cur.symbol;
                                cur = root;
                                if (pos == length) break outer;
                            }
                        }
                    }
                }
            }
            Files.write(out, result);
            System.out.println("Розпаковано: " + result.length + " байт");
        }
    }

    public static void main(String[] args) throws IOException {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        String mode = args.length > 0 ? args[0] : "demo";
        switch (mode) {
            case "demo": {
                String text;
                if (args.length > 1) {
                    text = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                } else {
                    System.out.print("Введіть фразу: ");
                    Scanner sc = new Scanner(System.in, StandardCharsets.UTF_8);
                    text = sc.hasNextLine() ? sc.nextLine() : "абабагаламага";
                }
                demo(text);
                break;
            }
            case "compress":
                if (args.length != 3) usage();
                else compress(Paths.get(args[1]), Paths.get(args[2]));
                break;
            case "decompress":
                if (args.length != 3) usage();
                else decompress(Paths.get(args[1]), Paths.get(args[2]));
                break;
            default:
                usage();
        }
    }

    static void usage() {
        System.out.println("Використання:\n"
                + "  java Huffman demo [\"фраза\"]\n"
                + "  java Huffman compress   <вхідний файл> <архів>\n"
                + "  java Huffman decompress <архів> <вихідний файл>");
    }
}
