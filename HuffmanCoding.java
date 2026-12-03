import java.util.*;

public class HuffmanCoding {

    static class Node implements Comparable<Node> {
        char ch;
        int freq;
        Node left, right;

        Node(char ch, int freq) {
            this.ch = ch;
            this.freq = freq;
        }

        Node(int freq, Node left, Node right) {
            this.ch = '\0';
            this.freq = freq;
            this.left = left;
            this.right = right;
        }

        boolean isLeaf() {
            return left == null && right == null;
        }

        @Override
        public int compareTo(Node other) {
            return Integer.compare(this.freq, other.freq);
        }
    }

    public static void main(String[] args) {
        String text = "абабагаламага";
        System.out.println("Початковий рядок: \"" + text + "\"\n");

        Map<Character, Integer> freqMap = new HashMap<>();
        for (char c : text.toCharArray()) {
            freqMap.put(c, freqMap.getOrDefault(c, 0) + 1);
        }

        PriorityQueue<Node> pq = new PriorityQueue<>();
        for (var entry : freqMap.entrySet()) {
            pq.add(new Node(entry.getKey(), entry.getValue()));
        }

        if (pq.size() == 1) {
            Node single = pq.poll();
            pq.add(new Node(single.freq, single, null));
        }

        while (pq.size() > 1) {
            Node left = pq.poll();
            Node right = pq.poll();
            pq.add(new Node(left.freq + right.freq, left, right));
        }

        Node root = pq.poll();

        Map<Character, String> huffmanCodes = new HashMap<>();
        buildCodes(root, "", huffmanCodes);

        System.out.println("Таблиця кодів Хаффмана:");
        for (var entry : huffmanCodes.entrySet()) {
            System.out.printf("'%c' (частота: %d) -> %s%n",
                    entry.getKey(), freqMap.get(entry.getKey()), entry.getValue());
        }

        StringBuilder encoded = new StringBuilder();
        for (char c : text.toCharArray()) {
            encoded.append(huffmanCodes.get(c));
        }

        String decoded = decode(encoded.toString(), root);

        int uniqueChars = freqMap.size();
        int bitsPerCharUniform = (uniqueChars <= 1) ? 1 : (int) Math.ceil(Math.log(uniqueChars) / Math.log(2));
        int uniformLength = text.length() * bitsPerCharUniform;
        int huffmanLength = encoded.length();

        System.out.println("\nЗакодований рядок: " + encoded);
        System.out.println("Декодований рядок: " + decoded);
        System.out.println("\n--- Порівняння ---");
        System.out.println("Довжина коду Хаффмана: " + huffmanLength + " біт");
        System.out.println("Довжина рівномірного коду (" + bitsPerCharUniform + " біт/символ): " + uniformLength + " біт");
        System.out.printf("Економія: %.2f%%%n", (1.0 - (double) huffmanLength / uniformLength) * 100);
    }

    private static void buildCodes(Node node, String code, Map<Character, String> huffmanCodes) {
        if (node == null) return;
        if (node.isLeaf()) {
            huffmanCodes.put(node.ch, code.isEmpty() ? "0" : code);
            return;
        }
        buildCodes(node.left, code + "0", huffmanCodes);
        buildCodes(node.right, code + "1", huffmanCodes);
    }

    private static String decode(String encoded, Node root) {
        StringBuilder decoded = new StringBuilder();
        Node current = root;
        for (char bit : encoded.toCharArray()) {
            current = (bit == '0') ? current.left : current.right;
            if (current.isLeaf()) {
                decoded.append(current.ch);
                current = root;
            }
        }
        return decoded.toString();
    }
}
