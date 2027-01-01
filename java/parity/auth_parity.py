"""Records IdentityServer4ServiceGrpc behaviour; run against the C# and Java servers and diff the output."""
import base64, hashlib, hmac, json, sys, time
import grpc
import IdentityServer4Service_pb2 as pb, IdentityServer4Service_pb2_grpc as rpc
KEY = b"1111111111111111"
b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b"=").decode()
def tok(payload, key=KEY, head={"alg": "HS256", "typ": "JWT"}):
    s = b64(json.dumps(head).encode()) + "." + b64(json.dumps(payload).encode())
    return s + "." + b64(hmac.new(key, s.encode(), hashlib.sha256).digest())
def dec(t):
    h, p, _ = t.split("."); d = lambda x: json.loads(base64.urlsafe_b64decode(x + "==")); return d(h), d(p)
T = int(time.time())
def tm(k, v):
    if k in ("nbf", "exp", "iat"):
        return "now%+dd" % round((float(v) - T) / 86400)
    return v
def payload(t):
    if not t: return None
    h, p = dec(t); return {"header": h, "payload": {k: tm(k, v) for k, v in p.items()}, "order": list(p)}
channel = grpc.insecure_channel("127.0.0.1:%s" % sys.argv[1])
s = rpc.IdentityServer4ServiceGrpcStub(channel)
# Map fields are serialized in random order by default, and the token keeps the order of the request.
s.GenerateToken = channel.unary_unary("/GPS.IdentityServer4GrpcServiceBase.IdentityServer4ServiceGrpc/GenerateToken",
    request_serializer=lambda m: m.SerializeToString(deterministic=True), response_deserializer=pb.GenerateTokenReply.FromString)
out = {}
def rr(r): return {"Code": r.Code, "Msg": r.Msg}
def call(name, f):
    try: out[name] = f()
    except grpc.RpcError as e: out[name] = {"grpc": e.code().name}
def gen(claims, i=0):
    r = s.GenerateToken(pb.GenerateTokenRequest(Claims=claims, Interval=i)); return {"reply": rr(r.ResultReply), "token": payload(r.Token)}
def ver(t):
    r = s.VerifyToken(pb.VerifyTokenRequest(Token=t)); return {"reply": rr(r.ResultReply), "code": r.ResultCode, "claims": {k: tm(k, v) for k, v in sorted(r.Claims.items())}}
def ref(t):
    r = s.RefreshToken(pb.RefreshTokenRequest(Token=t)); return {"reply": rr(r.ResultReply), "code": r.ResultCode, "token": payload(r.Token)}
claims = {"email": "a@b.c", "name": "koike", "role": "admin", "sub": "42", "custom": "中文"}
call("generate_default", lambda: gen(claims)); call("generate_3d", lambda: gen({"name": "x"}, 3)); call("generate_negative", lambda: gen({}, -1))
call("generate_interval_clash", lambda: gen({"interval": "9"}))
call("generate_aud", lambda: gen({"aud": "other", "name": "x"})); call("generate_nbf", lambda: gen({"nbf": "1", "e": "", "html": "<a>&'\"\\/\u2028\u0001"}))
call("generate_reserved", lambda: gen({"iss": "evil", "exp": "1"}))
base = {"iss": "smallchi", "aud": "smallchi", "nbf": T - 60, "exp": T + 86400}
cases = {
 "ok_real": s.GenerateToken(pb.GenerateTokenRequest(Claims=claims, Interval=3)).Token,
 "ok_all_mapped": tok({**base, **{k: "v_" + k for k in ["given_name","family_name","unique_name","nameid","oid","tid","upn","birthdate","gender","website","email","prn","actort","amr","acr","azp","sid","jti","nonce","scp","idp","at_hash","auth_time","typ","roles","group","groups","ver","primarysid","winaccountname","certthumbprint"]}}),
 "ok_no_interval": tok({**base, "name": "n"}), "ok_array_role": tok({**base, "role": ["a", "b"]}), "ok_number": tok({**base, "n": 5, "b": True, "f": 1.5}),
 "ok_nested": tok({**base, "o": {"a": 1}}), "ok_null": tok({**base, "z": None}),
 "expired": tok({**base, "exp": T - 3600, "nbf": T - 7200}), "expired_in_skew": tok({**base, "exp": T - 120, "nbf": T - 7200}),
 "not_yet": tok({**base, "nbf": T + 3600}), "nbf_in_skew": tok({**base, "nbf": T + 120}), "nbf_after_exp": tok({**base, "nbf": T + 90000}),
 "no_exp": tok({k: v for k, v in base.items() if k != "exp"}), "bad_sig": tok(base, b"2222222222222222"),
 "bad_sig_expired": tok({**base, "exp": T - 3600, "nbf": T - 7200}, b"2222222222222222"),
 "bad_issuer": tok({**base, "iss": "x"}), "bad_audience": tok({**base, "aud": "x"}), "no_issuer": tok({k: v for k, v in base.items() if k != "iss"}), "no_audience": tok({k: v for k, v in base.items() if k != "aud"}),
 "aud_array": tok({**base, "aud": ["x", "smallchi"]}),
 "alg_none": b64(b'{"alg":"none"}') + "." + b64(json.dumps(base).encode()) + ".", "garbage": "abc", "three_garbage": "a.b.c", "empty": "",
 "ok_date": tok({**base, "d": "2020-01-02T03:04:05Z"}), "ok_big": tok({**base, "l": 5000000000, "g": 1e20, "h": 1.0, "e": ""}), "ok_empty_array": tok({**base, "a": [], "m": [{"x": 1}, 2, "s"]}),
 "aud_other_first": tok({**base, "aud": ["smallchi", "x"]}), "aud_number": tok({**base, "aud": 1}), "exp_string": tok({**base, "exp": str(T + 86400)}), "exp_float": tok({**base, "exp": T + 86400.5}), "no_nbf": tok({k: v for k, v in base.items() if k != "nbf"}),
 "role_and_roles": tok({**base, "role": "a", "roles": "b"}), "short_name_json": tok({**base, "sub": {"a": [1, None, True]}}), "payload_array": b64(b'{"alg":"HS256"}') + "." + b64(b"[1]") + "." + b64(b"x"),
 "alg_hs512": tok(base, head={"alg": "HS512", "typ": "JWT"}), "alg_missing": tok(base, head={"typ": "JWT"}), "interval_0": tok({**base, "interval": "0"}), "interval_num": tok({**base, "interval": 4}), "interval_negative": tok({**base, "interval": "-1"}), "interval_space": tok({**base, "interval": " 2 "}), "interval_huge": tok({**base, "interval": "99999999"}),
 "bad_interval": tok({**base, "interval": "x"}), "interval_5": tok({**base, "interval": "5"}),
}
for n, t in cases.items():
    call("verify_" + n, lambda: ver(t)); call("refresh_" + n, lambda: ref(t))
json.dump(out, open(sys.argv[2], "w"), ensure_ascii=False, indent=1, sort_keys=True)
