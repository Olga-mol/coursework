package org.example;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class Main {
    private static final String DEFAULT_EXAMPLE = "example1";
    private static final String INPUT_FILE_NAME = "in.txt";
    private static final String OUTPUT_FILE_NAME = "out.txt";

    private static class Edge {
        int from;
        int to;
        long weight;
        Edge previous;

        Edge(int from, int to, long weight, Edge previous) {
            this.from = from;
            this.to = to;
            this.weight = weight;
            this.previous = previous;
        }
    }

    private static List<Edge> solve(int vertexCount, int root, List<Edge> edges) {
        Edge[] minIncoming = new Edge[vertexCount];

        for (Edge edge : edges) {
            if (edge.from == edge.to || edge.to == root) {
                continue;
            }
            if (minIncoming[edge.to] == null
                    || edge.weight < minIncoming[edge.to].weight) {
                minIncoming[edge.to] = edge;
            }
        }

        for (int vertex = 0; vertex < vertexCount; vertex++) {
            if (vertex != root && minIncoming[vertex] == null) {
                return null;
            }
        }

        int[] component = new int[vertexCount];
        int[] visitedAt = new int[vertexCount];
        Arrays.fill(component, -1);
        int cycleCount = 0;

        for (int start = 0; start < vertexCount; start++) {
            int vertex = start;
            while (vertex != root
                    && component[vertex] == -1
                    && visitedAt[vertex] != start + 1) {
                visitedAt[vertex] = start + 1;
                vertex = minIncoming[vertex].from;
            }

            if (vertex != root
                    && component[vertex] == -1
                    && visitedAt[vertex] == start + 1) {
                int current = vertex;
                do {
                    component[current] = cycleCount;
                    current = minIncoming[current].from;
                } while (current != vertex);
                cycleCount++;
            }
        }

        if (cycleCount == 0) {
            List<Edge> result = new ArrayList<>();
            for (int vertex = 0; vertex < vertexCount; vertex++) {
                if (vertex != root) {
                    result.add(minIncoming[vertex]);
                }
            }
            return result;
        }

        int cycleComponents = cycleCount;
        int componentCount = cycleCount;
        for (int vertex = 0; vertex < vertexCount; vertex++) {
            if (component[vertex] == -1) {
                component[vertex] = componentCount++;
            }
        }

        List<Edge> contractedEdges = new ArrayList<>();
        for (Edge edge : edges) {
            int fromComponent = component[edge.from];
            int toComponent = component[edge.to];
            if (fromComponent == toComponent || edge.to == root) {
                continue;
            }
            long adjustedWeight = edge.weight - minIncoming[edge.to].weight;
            contractedEdges.add(new Edge(
                    fromComponent, toComponent, adjustedWeight, edge));
        }

        List<Edge> contractedTree = solve(
                componentCount, component[root], contractedEdges);
        if (contractedTree == null) {
            return null;
        }

        List<Edge> result = new ArrayList<>();
        boolean[] enteredCycle = new boolean[cycleComponents];
        int[] entryVertex = new int[cycleComponents];
        Arrays.fill(entryVertex, -1);

        for (Edge contractedEdge : contractedTree) {
            Edge previousEdge = contractedEdge.previous;
            result.add(previousEdge);
            int targetComponent = component[previousEdge.to];
            if (targetComponent < cycleComponents) {
                enteredCycle[targetComponent] = true;
                entryVertex[targetComponent] = previousEdge.to;
            }
        }

        for (int vertex = 0; vertex < vertexCount; vertex++) {
            int currentComponent = component[vertex];
            if (currentComponent < cycleComponents
                    && vertex != entryVertex[currentComponent]) {
                result.add(minIncoming[vertex]);
            }
        }

        for (int cycle = 0; cycle < cycleComponents; cycle++) {
            if (!enteredCycle[cycle]) {
                return null;
            }
        }
        return result;
    }

    private static boolean allReachable(
            int vertexCount, int root, List<Edge> edges) {
        List<List<Integer>> adjacency = new ArrayList<>();
        for (int i = 0; i < vertexCount; i++) {
            adjacency.add(new ArrayList<>());
        }
        for (Edge edge : edges) {
            adjacency.get(edge.from).add(edge.to);
        }

        boolean[] visited = new boolean[vertexCount];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(root);
        visited[root] = true;

        while (!queue.isEmpty()) {
            int vertex = queue.remove();
            for (int next : adjacency.get(vertex)) {
                if (!visited[next]) {
                    visited[next] = true;
                    queue.add(next);
                }
            }
        }

        for (boolean reached : visited) {
            if (!reached) {
                return false;
            }
        }
        return true;
    }

    private static Path findProjectRoot() throws IOException {
        List<Path> startingPoints = new ArrayList<>();
        startingPoints.add(Path.of(System.getProperty("user.dir")));

        try {
            Path classLocation = Path.of(Main.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            startingPoints.add(classLocation);
        } catch (Exception ignored) {
            // Если расположение .class получить не удалось, достаточно user.dir.
        }

        for (Path start : startingPoints) {
            Path current = start.toAbsolutePath().normalize();
            while (current != null) {
                Path expectedInput = current.resolve("examples")
                        .resolve(DEFAULT_EXAMPLE)
                        .resolve(INPUT_FILE_NAME);
                if (Files.isRegularFile(expectedInput)) {
                    return current;
                }
                current = current.getParent();
            }
        }

        throw new IOException(
                "Не удалось найти папку проекта. Ожидается файл examples/"
                        + DEFAULT_EXAMPLE + "/" + INPUT_FILE_NAME
                        + ". Проверьте структуру проекта и наличие примера.");
    }

    private static Path[] resolveFiles(String[] args) throws IOException {
        if (args.length > 2) {
            throw new IllegalArgumentException(
                    "Допускается не более двух аргументов: входной и выходной файлы.");
        }

        if (args.length >= 1) {
            Path input = Path.of(args[0]).toAbsolutePath().normalize();
            Path output = args.length == 2
                    ? Path.of(args[1]).toAbsolutePath().normalize()
                    : input.resolveSibling(OUTPUT_FILE_NAME);
            return new Path[]{input, output};
        }

        Path projectRoot = findProjectRoot();
        Path exampleDirectory = projectRoot.resolve("examples").resolve(DEFAULT_EXAMPLE);
        return new Path[]{
                exampleDirectory.resolve(INPUT_FILE_NAME),
                exampleDirectory.resolve(OUTPUT_FILE_NAME)
        };
    }

    public static void main(String[] args) throws IOException {
        Path[] files = resolveFiles(args);
        Path inputPath = files[0];
        Path outputPath = files[1];

        if (!Files.isRegularFile(inputPath)) {
            throw new IOException("Входной файл не найден: " + inputPath);
        }
        if (outputPath.getParent() != null) {
            Files.createDirectories(outputPath.getParent());
        }

        try (BufferedReader reader = Files.newBufferedReader(
                inputPath, StandardCharsets.UTF_8);
             PrintWriter writer = new PrintWriter(Files.newBufferedWriter(
                     outputPath, StandardCharsets.UTF_8))) {

            String firstLine = reader.readLine();
            String secondLine = reader.readLine();
            if (firstLine == null || secondLine == null) {
                throw new IllegalArgumentException(
                        "Входной файл должен содержать количество вершин и номер корня.");
            }

            int vertexCount = Integer.parseInt(firstLine.trim());
            int root = Integer.parseInt(secondLine.trim()) - 1;

            if (vertexCount <= 0 || root < 0 || root >= vertexCount) {
                throw new IllegalArgumentException(
                        "Некорректное количество вершин или номер корня.");
            }

            List<Edge> edges = new ArrayList<>();
            for (int from = 0; from < vertexCount; from++) {
                String line = reader.readLine();
                if (line == null) {
                    throw new IllegalArgumentException(
                            "Не хватает строк матрицы смежности.");
                }
                String trimmedLine = line.trim();
                String[] values = trimmedLine.isEmpty()
                        ? new String[0] : trimmedLine.split("\\s+");
                if (values.length != vertexCount) {
                    throw new IllegalArgumentException(
                            "В каждой строке матрицы должно быть "
                                    + vertexCount + " элементов.");
                }

                for (int to = 0; to < vertexCount; to++) {
                    long weight = Long.parseLong(values[to]);
                    if (weight < 0) {
                        throw new IllegalArgumentException(
                                "По условию вес каждой дуги должен быть положительным.");
                    }
                    if (weight > 0) {
                        edges.add(new Edge(from, to, weight, null));
                    }
                }
            }

            writer.println("Минимальное ориентированное дерево путей (корень "
                    + (root + 1) + "):");

            if (!allReachable(vertexCount, root, edges)) {
                writer.println(
                        "Решение отсутствует: не все вершины достижимы из корня.");
                return;
            }

            List<Edge> answer = solve(vertexCount, root, edges);
            if (answer == null) {
                writer.println(
                        "Решение отсутствует: корневая арборесценция не существует.");
                return;
            }

            answer.sort(Comparator
                    .comparingInt((Edge edge) -> edge.from)
                    .thenComparingInt(edge -> edge.to));

            long totalWeight = 0;
            for (Edge edge : answer) {
                writer.printf("  %d -> %d (вес %d)%n",
                        edge.from + 1, edge.to + 1, edge.weight);
                totalWeight += edge.weight;
            }
            writer.println("Сумма весов дуг дерева: " + totalWeight);
        }

        System.out.println("Готово. Результат сохранён в: " + outputPath);
    }
}
