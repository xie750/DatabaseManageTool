package com.example.webmysql.security;

import com.example.webmysql.common.BizException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// View SQL security validator: rule-based + identifier whitelist.
// Rules: no semicolons, no comments, no dangerous functions, all identifiers pass whitelist.
public class ViewSqlValidator {

    private static final List<String> DANGEROUS_FUNCTIONS = List.of(
            "sleep", "benchmark", "into outfile", "into dumpfile",
            "load_file", "sys_eval", "sys_exec"
    );

    private static final Pattern IDENTIFIER_PATTERN =
            Pattern.compile("(?:`([^`]+)`|\\b([a-zA-Z_][a-zA-Z0-9_]*)\\b)");

    private static final Pattern COMMENT_PATTERN =
            Pattern.compile("/\\*.*?\\*/|--\\s.*?(?:\\n|$)|#\\s.*?(?:\\n|$)");

    private ViewSqlValidator() {
    }

    public static String validate(String viewDefinition) {
        if (viewDefinition == null || viewDefinition.isBlank()) {
            throw new BizException("View SQL cannot be empty");
        }

        String sql = viewDefinition.trim();

        if (sql.contains(";")) {
            throw new BizException("View SQL must not contain semicolons");
        }

        if (COMMENT_PATTERN.matcher(sql).find()) {
            throw new BizException("View SQL must not contain SQL comments");
        }

        String lowerSql = sql.toLowerCase();
        for (String dangerous : DANGEROUS_FUNCTIONS) {
            if (lowerSql.matches(".*\\b" + Pattern.quote(dangerous) + "\\b.*")) {
                throw new BizException("View SQL contains disallowed function: " + dangerous);
            }
        }

        List<String> invalidIdentifiers = new ArrayList<>();
        Matcher matcher = IDENTIFIER_PATTERN.matcher(sql);
        while (matcher.find()) {
            String identifier = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (identifier == null || identifier.matches("\\d+")) {
                continue;
            }
            if (COMMON_SQL_KEYWORDS.contains(identifier.toLowerCase())) {
                continue;
            }
            try {
                SqlIdentifierValidator.validate(identifier, "SQL identifier");
            } catch (BizException ex) {
                invalidIdentifiers.add(identifier);
            }
        }
        if (!invalidIdentifiers.isEmpty()) {
            throw new BizException("View SQL contains invalid identifiers: " + String.join(", ", invalidIdentifiers));
        }

        return sql;
    }

    private static final Set<String> COMMON_SQL_KEYWORDS;
    static {
        Set<String> k = new HashSet<>();
        k.add("select"); k.add("from"); k.add("where"); k.add("as"); k.add("on");
        k.add("join"); k.add("left"); k.add("right"); k.add("inner"); k.add("outer");
        k.add("full"); k.add("cross"); k.add("natural"); k.add("order"); k.add("by");
        k.add("group"); k.add("having"); k.add("limit"); k.add("offset"); k.add("and");
        k.add("or"); k.add("not"); k.add("null"); k.add("true"); k.add("false");
        k.add("asc"); k.add("desc"); k.add("between"); k.add("in"); k.add("like");
        k.add("is"); k.add("distinct"); k.add("count"); k.add("sum"); k.add("avg");
        k.add("max"); k.add("min"); k.add("coalesce"); k.add("ifnull"); k.add("cast");
        k.add("convert"); k.add("case"); k.add("when"); k.add("then"); k.add("else");
        k.add("end"); k.add("union"); k.add("all"); k.add("exists"); k.add("values");
        k.add("set"); k.add("update"); k.add("delete"); k.add("insert"); k.add("create");
        k.add("table"); k.add("drop"); k.add("alter"); k.add("index"); k.add("view");
        k.add("database"); k.add("show"); k.add("describe"); k.add("explain");
        k.add("into"); k.add("using"); k.add("key"); k.add("primary"); k.add("unique");
        k.add("fulltext"); k.add("int"); k.add("bigint"); k.add("tinyint");
        k.add("smallint"); k.add("mediumint"); k.add("decimal"); k.add("float");
        k.add("double"); k.add("date"); k.add("datetime"); k.add("timestamp");
        k.add("time"); k.add("year"); k.add("char"); k.add("varchar"); k.add("binary");
        k.add("varbinary"); k.add("text"); k.add("blob"); k.add("enum"); k.add("set");
        k.add("json"); k.add("boolean"); k.add("unsigned"); k.add("zerofill");
        k.add("auto_increment"); k.add("default"); k.add("current_timestamp");
        k.add("current_date"); k.add("current_time"); k.add("interval"); k.add("now");
        k.add("curdate"); k.add("curtime"); k.add("sysdate"); k.add("utc_date");
        k.add("utc_time"); k.add("utc_timestamp"); k.add("unix_timestamp");
        k.add("from_unixtime"); k.add("concat"); k.add("concat_ws"); k.add("format");
        k.add("length"); k.add("char_length"); k.add("character_length");
        k.add("locate"); k.add("position"); k.add("instr"); k.add("left"); k.add("right");
        k.add("substring"); k.add("mid"); k.add("trim"); k.add("ltrim"); k.add("rtrim");
        k.add("upper"); k.add("lower"); k.add("reverse"); k.add("repeat"); k.add("space");
        k.add("replace"); k.add("strcmp"); k.add("ifnull"); k.add("greatest");
        k.add("least"); k.add("isnull"); k.add("if"); k.add("abs"); k.add("sqrt");
        k.add("round"); k.add("floor"); k.add("ceiling"); k.add("mod"); k.add("power");
        k.add("rand"); k.add("now"); k.add("date_add"); k.add("date_sub");
        k.add("datediff"); k.add("timestampdiff"); k.add("extract"); k.add("year");
        k.add("month"); k.add("day"); k.add("hour"); k.add("minute"); k.add("second");
        k.add("microsecond"); k.add("quarter"); k.add("week"); k.add("sign");
        k.add("sin"); k.add("cos"); k.add("tan"); k.add("log"); k.add("exp");
        k.add("pi"); k.add("version"); k.add("user"); k.add("database"); k.add("schema");
        k.add("constraint"); k.add("foreign"); k.add("references"); k.add("cascade");
        k.add("engine"); k.add("charset"); k.add("collate"); k.add("comment");
        k.add("enable"); k.add("disable"); k.add("partition"); k.add("clustered");
        k.add("nonclustered"); k.add("checksum"); k.add("row_format");
        k.add("delayed"); k.add("low_priority"); k.add("high_priority");
        k.add("straight_join"); k.add("sql_small_result"); k.add("sql_big_result");
        k.add("sql_calc_found_rows"); k.add("distinctrow"); k.add("priority");
        k.add("concurrent"); k.add("local"); k.add("temporary"); k.add("algorithm");
        k.add("definer"); k.add("invoker"); k.add("security"); k.add("contains");
        k.add("no"); k.add("data"); k.add("without"); k.add("with"); k.add("check");
        k.add("enforced"); k.add("visible"); k.add("invisible"); k.add("storage");
        k.add("autoextend_size"); k.add("max_size"); k.add("nodegroup");
        k.add("tablespace"); k.add("compression"); k.add("block_size");
        k.add("wait"); k.add("nowait"); k.add("offline"); k.add("online");
        k.add("instant"); k.add("rebuild"); k.add("repair"); k.add("quick");
        k.add("force"); k.add("ignore"); k.add("reorganize"); k.add("partitioning");
        k.add("subpartition"); k.add("template"); k.add("undo"); k.add("redo");
        k.add("flush"); k.add("kill"); k.add("purge"); k.add("reset"); k.add("restart");
        k.add("shutdown"); k.add("startup"); k.add("status"); k.add("variables");
        k.add("processlist"); k.add("profiles"); k.add("engines"); k.add("collation");
        k.add("character_set"); k.add("privileges"); k.add("grants");
        k.add("replication"); k.add("slave"); k.add("master"); k.add("binary");
        k.add("relay"); k.add("io"); k.add("sql"); k.add("until"); k.add("gtid");
        k.add("execute"); k.add("log"); k.add("binlog"); k.add("relaylog");
        k.add("slowlog"); k.add("generallog"); k.add("errorlog"); k.add("audit");
        k.add("plugin"); k.add("install"); k.add("uninstall"); k.add("require");
        k.add("file"); k.add("path"); k.add("load"); k.add("data"); k.add("infile");
        k.add("outfile"); k.add("dumpfile"); k.add("fields"); k.add("terminated");
        k.add("enclosed"); k.add("escaped"); k.add("lines"); k.add("ignore");
        k.add("replace"); k.add("into"); k.add("duplicate"); k.add("key");
        k.add("update"); k.add("on"); k.add("duplicate"); k.add("update");
        COMMON_SQL_KEYWORDS = Set.copyOf(k);
    }
}
