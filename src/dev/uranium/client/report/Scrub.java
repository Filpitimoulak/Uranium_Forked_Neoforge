package dev.uranium.client.report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Takes out of a text what belongs to a person: names, accounts, tokens, addresses, folders, chat. In doubt it takes out too much, a report is
 * still useful without a version that looks like an address.
 */
public final class Scrub {
   private static final String PLAYER = "<player>";
   private static final String ID = "<id>";
   private static final String TOKEN = "<token>";
   private static final String ADDRESS = "<address>";
   private static final String SERVER = "<server>";
   private static final int ANY = Pattern.CASE_INSENSITIVE;
   /** Names of the computer's user that are everyday words in a log. In folders they are found anyway. */
   private static final Set<String> EVERYDAY = Set.of("user", "users", "root", "admin", "administrator", "minecraft", "java", "home", "player", "game", "client", "server", "render", "main", "uranium", "neoforge", "world", "localhost", "linux", "ubuntu", "debian", "fedora", "archlinux");
   private static final Pattern NEW_LINE_OF_LOG = Pattern.compile("^\\[[^\\]]*\\d{1,2}:\\d{2}:\\d{2}.*");
   /** Chat, in the player's own log and in that of the server inside the game. */
   private static final Pattern CHAT = Pattern.compile("^(\\[.*?\\]: )(?:\\[System\\] )?(?:\\[CHAT\\]|\\[Not Secure\\]|<[^>]{1,64}> ).*");
   /** What a known player said with /say or /me. A command of theirs has a colon behind the name and may stay. */
   private static final Pattern SAID = Pattern.compile("^(\\[.*?\\]: )(?:\\[<player>\\]|\\* <player>) .*");
   /** The names of folders may have blanks in them, so up to the next slash or the end of the line. */
   private static final String PERSON = "(?:[^\\\\/\\r\\n:*?\"'<>|]{1,64}(?=[\\\\/])|[^\\\\/\\s:*?\"'<>|,;)\\]]+)";
   /** Who came and went, for lines about them that nothing else gives away, as "Name fell from a high place". */
   private static final Pattern CAME_OR_WENT = Pattern.compile("\\]: (?:UUID of player )?(\\w{3,16})(?:\\[/|\\[local| joined the game| left the game| lost connection| is [0-9a-f]{8}-)");
   /** A server can make lines of any length, and long ones take the patterns below minutes. */
   private static final int LONGEST_LINE = 2000;
   /** So many letters of a token in a row are a piece of it, for tokens that were broken over lines or cut off. */
   private static final int PIECE = 12;
   private final Set<String> pieces = new HashSet<>();
   private final List<Step> steps = new ArrayList<>();

   /** secrets: what is known by its value, and what to write instead. */
   public Scrub(Map<String, String> secrets) {
      Map<String, String> known = new LinkedHashMap<>();
      secrets.entrySet().stream().sorted(Comparator.comparingInt(entry -> -entry.getKey().length())).forEach(entry -> known.put(entry.getKey(), entry.getValue()));

      known.forEach((secret, instead) -> {
         if (!secret.isBlank() && !((instead.equals("<user>") || instead.equals("<world>")) && EVERYDAY.contains(secret.toLowerCase(Locale.ROOT)))) {
            this.add(alone(secret), ANY | Pattern.UNICODE_CASE, instead);
         }

         if (instead.equals(TOKEN) && secret.length() >= 2 * PIECE) {
            for (int i = 0; i + PIECE <= secret.length(); i++) {
               this.pieces.add(secret.substring(i, i + PIECE));
            }
         }
      });
      // folders: Windows, also with doubled or turned slashes, then Linux and macOS, then disks that a desktop opened for its user
      this.add("[a-z]:[\\\\/]+(?:users|documents and settings|benutzer)[\\\\/]+" + PERSON, ANY, "~");
      this.add("[\\\\/]+(?:var[\\\\/]+)?(?:home|Users)[\\\\/]+" + PERSON, 0, "~");
      this.add("/(?:run/)?media/" + PERSON, 0, "<disk>");
      this.add("([\\\\/]saves[\\\\/]+)" + PERSON, ANY, "$1<world>");
      // the name of a computer in a Windows network
      this.add("(?<![\\w:~>.\\\\])\\\\{2,4}(?!<)[\\w.-]+(?=\\\\)", 0, "<computer>");
      // tokens and what an account is started with
      this.add("\\beyJ[\\w-]{5,}(?:\\.[\\w-]*){1,4}", 0, TOKEN);
      this.add("(session id is )\\S+", ANY, "$1" + TOKEN);
      this.add("(--(?:username|uuid|xuid|clientId|accessToken|userProperties|profileProperties|proxyUser|proxyPass|proxyHost|quickPlayMultiplayer|server)[ =,]+)[^\\s,\\]]+", ANY, "$1" + TOKEN);
      this.add("\\b((?:access|session|refresh|auth|client|id|user|bearer|login)[_ -]?(?:token|id|secret)|xuid|password|passwd|authorization|api[_-]?key|secret|token|cookie)(\"?\\s*[:=]\\s*\"?)(?:(?:bearer|basic|xbl3\\.0)\\s+)?[^\\s\",;&}\\]]+", ANY, "$1$2" + TOKEN);
      this.add("\\b(bearer )[^\\s\",;]+", ANY, "$1" + TOKEN);
      this.add("(https?://[^\\s?\"'<>]+)\\?[^\\s\"'<>)]*", ANY, "$1?" + TOKEN);
      // players
      this.add("(Setting user: ).*", ANY, "$1" + PLAYER);
      this.add("(UUID of player ).+?( is )", ANY, "$1" + PLAYER + "$2");
      this.add("(: )[^\\s\\[\\]:]{1,40}(\\[(?:/|local))", 0, "$1" + PLAYER + "$2");
      this.add("(: )[^\\s\\[\\]:]{1,40}( (?:joined the game|left the game|lost connection|has made the advancement|has completed the challenge|has reached the goal))", 0, "$1" + PLAYER + "$2");
      this.add("ServerLevel\\[[^\\]\\r\\n]*\\]", 0, "ServerLevel[<world>]");
      this.add("\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b", ANY, ID);
      this.add("(?<![\\w-])[0-9a-f]{32,}(?![\\w-])", ANY, ID);
      this.add("(?<![\\w./-])(?=[\\w-]*\\d)(?=[\\w-]*[A-Za-z])[\\w-]{40,}", 0, TOKEN);
      this.add("(?<![\\w.+-])[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+", 0, "<mail>");
      // where somebody came into the world, the text says the place only where its first lines say so
      this.add("( logged in with entity id \\d+ at )\\(.*", 0, "$1<place>");
      // servers
      this.add("(Connecting to ).+?, ?\\d+", ANY, "$1" + SERVER);
      this.add("(UnknownHostException: )([^\\s:]+)(?:: \\2(?![\\w.-]))?", 0, "$1" + SERVER);
      this.add("(?<![\\w.-])[\\w.-]*/<unresolved>(?::\\d+)?", 0, SERVER);
      this.add("(?<![\\w.-])[\\w-]+(?:\\.[\\w-]+)*/(?=(?:\\d{1,3}\\.){3}\\d{1,3}\\b)", 0, SERVER + "/");
      this.add("(?<![\\w./-])(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+(?!(?:java|kt|kts|scala|groovy|class|json|json5|toml|cfg|jar|fsh|vsh|csh|glsl|comp|properties|txt|cpp|c|h):)[a-z]{2,24}:\\d{2,5}\\b", ANY, SERVER);
      // not the version of Java, which has four numbers too
      this.add("(?<!Java )(?<![\\w.])(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?::\\d{1,5})?(?![\\w]|\\.\\d)", 0, ADDRESS);
      this.add("(?<![\\w:-])(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}(?![\\w:-])", ANY, ADDRESS);
      // Eight groups, or fewer with a :: between them. A time like 08:17:30 has neither.
      this.add("(?<![\\w:])\\[?(?:(?:[0-9a-f]{1,4}:){7}[0-9a-f]{1,4}|(?:[0-9a-f]{1,4}(?::[0-9a-f]{1,4}){0,6})?::(?:[0-9a-f]{1,4}(?::[0-9a-f]{1,4}){0,6})?(?:<address>)?)(?:%\\w+)?(?:/\\d{1,3})?(?:\\](?::\\d{1,5})?)?(?![\\w:])", ANY, ADDRESS);
   }

   private void add(String pattern, int flags, String instead) {
      this.steps.add(new Step(Pattern.compile(pattern, flags), instead));
   }

   public String clean(String text) {
      return clean(this.withoutPieces(text), this.steps);
   }

   private static String clean(String text, List<Step> steps) {
      String result = text;

      for (Step step : steps) {
         // secrets are written as they are, the groups of the others have to stay groups
         result = step.pattern.matcher(result).replaceAll(step.instead);
      }

      return result;
   }

   /** Also right behind an underline, as in the names of files. */
   private static String alone(String secret) {
      return "(?<![\\p{L}\\p{N}])" + Pattern.quote(secret) + "(?![\\p{L}\\p{N}])";
   }

   private String withoutPieces(String text) {
      if (this.pieces.isEmpty()) {
         return text;
      }

      StringBuilder result = null;
      int done = 0;

      for (int i = 0; i + PIECE <= text.length(); i++) {
         if (this.pieces.contains(text.substring(i, i + PIECE))) {
            int end = i + PIECE;

            while (end < text.length() && this.pieces.contains(text.substring(end - PIECE + 1, end + 1))) {
               end++;
            }

            result = result == null ? new StringBuilder() : result;
            result.append(text, done, i).append(TOKEN);
            done = end;
            i = end - 1;
         }
      }

      return result == null ? text : result.append(text, done, text.length()).toString();
   }

   /** Cut at a blank, so that no half of a secret is left. */
   private static String cut(String line) {
      return line.length() <= LONGEST_LINE ? line : line.substring(0, Math.max(0, line.lastIndexOf(' ', LONGEST_LINE))) + " <cut>";
   }

   private static List<Step> names(List<String> lines) {
      Set<String> names = new HashSet<>();

      for (String line : lines) {
         Matcher found = CAME_OR_WENT.matcher(line);
         if (found.find() && !EVERYDAY.contains(found.group(1).toLowerCase(Locale.ROOT))) {
            names.add(found.group(1));
         }
      }

      // longest first, and all in one, a server may have seen thousands
      String all = names.stream().sorted(Comparator.comparingInt(name -> -name.length())).map(Pattern::quote).collect(Collectors.joining("|"));
      return names.isEmpty() ? List.of() : List.of(new Step(Pattern.compile("(?<![\\p{L}\\p{N}])(?:" + all + ")(?![\\p{L}\\p{N}])"), PLAYER));
   }

   /** The last lines of a log, without chat. Everything is read from the start: what follows a line of chat without a time belongs to it. */
   public String log(List<String> whole, int most) {
      List<String> lines = whole.stream().map(Scrub::cut).toList();
      List<Step> names = names(lines);
      List<String> result = new ArrayList<>();
      // The first lines may be the end of something that began before them.
      boolean chat = true;

      for (String line : lines) {
         if (NEW_LINE_OF_LOG.matcher(line).matches()) {
            String clean = clean(this.clean(line), names);
            Matcher found = CHAT.matcher(line);
            chat = found.matches() || (found = SAID.matcher(clean)).matches();
            result.add(chat ? found.group(1) + "[CHAT] <left out>" : clean);
         } else if (!chat) {
            result.add(clean(this.clean(line), names));
         }
      }

      return String.join("\n", result.subList(Math.max(0, result.size() - most), result.size()));
   }

   private record Step(Pattern pattern, String instead) {
   }
}
