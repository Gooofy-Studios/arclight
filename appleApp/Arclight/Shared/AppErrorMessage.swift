import Shared

extension AppError {
    var message: String {
        switch onEnum(of: self) {
        case .unreachable: "Can't reach the server. Check the address and that you're on the same network."
        case .unauthorized: "The server rejected the username or password."
        case .server(let error): "The server returned an error (\(error.status))."
        case .unexpected(let error): error.message ?? "Something went wrong."
        }
    }
}
