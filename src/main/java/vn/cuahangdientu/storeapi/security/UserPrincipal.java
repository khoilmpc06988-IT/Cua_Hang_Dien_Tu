package vn.cuahangdientu.storeapi.security;

import java.util.List;

public record UserPrincipal(long userId, String username, List<String> roles) {
}
