package de.thws.adapters.in.api.rest;

public class Constants {

    public static final String USER_HEADER = "X-auth-user";
    public static final String PASSWORD_HEADER = "X-auth-password";
    public static final String TOKEN_HEADER = "X-auth-token";

    public static final String FILENAME_HEADER = "X-Filename";
    public static final String PURPOSE_HEADER = "X-Purpose";
    public static final String EXPIRES_AT_HEADER = "X-Expires-At";
    public static final String VIEW_LIMIT_HEADER = "X-View-Limit";
    public static final String SIZE_HEADER = "X-Size-Bytes";

    public static final String AUTHORIZATION_HEADER = "Authorization";

    //////////////////////
    // Path + rel names  //
    //////////////////////
    public static final String METHOD_POST = "post";
    public static final String METHOD_GET = "get";
    public static final String METHOD_DELETE = "delete";
    public static final String METHOD_PATCH = "patch";

    public static final String ENTRY = "entry";
    public static final String ID_PLACEHOLDER = "{id}";

    // Dispatcher
    public static final String DISPATCHER_PATH = "/";
    public static final String DISPATCHER_STATE = "dispatcher";

    // Users (register)
    public static final String USERS_NAME = "users";
    public static final String USERS_PATH = DISPATCHER_PATH + USERS_NAME;
    public static final String POST_USERS_STATE = METHOD_POST + USERS_NAME;

    // Sessions (login)
    public static final String SESSIONS_NAME = "sessions";
    public static final String SESSIONS_PATH = DISPATCHER_PATH + SESSIONS_NAME;
    public static final String POST_SESSIONS_STATE = METHOD_POST + SESSIONS_NAME;
    public static final String GET_SESSIONS_STATE = METHOD_GET + SESSIONS_NAME;

    // Inbox
    public static final String INBOX_NAME = "inbox";
    public static final String INBOX_PATH = DISPATCHER_PATH + INBOX_NAME;
    public static final String GET_INBOX_STATE = METHOD_GET + INBOX_NAME;

    // Files
    public static final String FILES_NAME = "files";
    public static final String FILES_PATH = DISPATCHER_PATH + FILES_NAME;
    public static final String POST_FILES_STATE = METHOD_POST + FILES_NAME;
    public static final String GET_FILES_ENTRY_STATE = METHOD_GET + FILES_NAME + ENTRY;
    public static final String DELETE_FILES_ENTRY_STATE = METHOD_DELETE + FILES_NAME + ENTRY;
    public static final String PATCH_FILES_ENTRY_STATE = METHOD_PATCH + FILES_NAME + ENTRY;

    public static final String FILES_ENTRY_PATH = FILES_PATH + "/" + ID_PLACEHOLDER;

    public static final String REL_SELF = "self";
    public static final String REL_PREV = "prev";
    public static final String REL_NEXT = "next";

    public static final String REL_DOWNLOAD = "download";
    public static final String REL_DELETE = "delete";
    public static final String REL_PATCH = "patch";

    public static final String REL_POST_USERS = "postUsers";
    public static final String REL_POST_SESSIONS = "postSessions";

    public static final String REL_SESSIONS = "sessions";
    public static final String REL_INBOX = "inbox";
    public static final String REL_FILES = "files";

}
